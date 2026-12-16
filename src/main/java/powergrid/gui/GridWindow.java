package powergrid.gui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import powergrid.model.GridEvent;
import powergrid.model.GridListener;
import powergrid.model.GridModel;
import powergrid.model.GridSnapshot;

// Окно «Сеть»: суммарное потребление, предел мощности, питание сети, журнал событий
public class GridWindow extends Stage implements GridListener {

    private final GridModel ctrl;
    private final LevelIndicator indicator;
    private final Label voltage = new Label();
    private final Label time = new Label();
    private final Label energy = new Label();
    private final Label count = new Label();
    private final CheckBox mains = new CheckBox("Сеть включена");
    private final TextArea log = new TextArea();
    private double limit;

    public GridWindow(GridModel ctrl) {
        this.ctrl = ctrl;
        setTitle("Сеть: суммарное потребление");
        this.limit = ctrl.getSnapshot().powerLimit();

        // индикатор получает очередное значение через интерфейс слушателя с заданной частотой
        indicator = new LevelIndicator(0, limit * 1.2, 0, 0, limit * 0.8, limit, "Вт",
                () -> ctrl.getSnapshot().totalPower(), 200);

        Spinner<Double> limitSpinner = UiUtil.doubleSpinner(limit, 100, 20000, 100);
        limitSpinner.valueProperty().addListener((o, was, v) -> {
            limit = v;
            ctrl.setPowerLimit(limit);
            double lim = limit;
            UiUtil.onSwing(() -> {
                indicator.setRange(0, lim * 1.2);
                indicator.setZones(0, 0, lim * 0.8, lim);
            });
        });
        mains.setSelected(ctrl.getSnapshot().gridOn());
        mains.setOnAction(e -> ctrl.setGridOn(mains.isSelected()));
        Button reset = new Button("Сбросить перегрузку (подать напряжение)");
        reset.setOnAction(e -> ctrl.setGridOn(true));

        VBox controls = new VBox(6, voltage, time, energy, count, new Region(), mains,
                new Label("Предел мощности, Вт:"), limitSpinner, reset);
        controls.setPadding(new Insets(10));

        log.setEditable(false);
        log.setPrefRowCount(7);
        TitledPane logPane = new TitledPane("События", log);
        logPane.setCollapsible(false);

        BorderPane root = new BorderPane();
        root.setLeft(UiUtil.swing(indicator));
        root.setCenter(controls);
        root.setBottom(logPane);
        setScene(new Scene(root, 640, 420));

        ctrl.addListener(this);   // подписка на данные и события
        setOnHidden(e -> ctrl.removeListener(this));   // отписка при закрытии
    }

    @Override
    public void onUpdate(GridSnapshot s) {
        Platform.runLater(() -> {
            voltage.setText(String.format("Напряжение: %s", s.gridOn() ? "220 В" : "0 В (сеть отключена)"));
            time.setText(String.format("Модельное время: %.0f с", s.simTime()));
            energy.setText(String.format("Потреблено энергии: %.2f Вт·ч", s.energyWh()));
            count.setText("Подключено потребителей: " + s.consumers().size());
            mains.setSelected(s.gridOn());
        });
    }

    @Override
    public void onEvent(GridEvent e) {
        Platform.runLater(() -> {
            log.appendText(e + "\n");
            log.setScrollTop(Double.MAX_VALUE);
        });
    }
}
