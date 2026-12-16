package powergrid.gui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.embed.swing.SwingNode;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import powergrid.model.ConsumerInfo;
import powergrid.model.ConsumerType;
import powergrid.model.GridEvent;
import powergrid.model.GridListener;
import powergrid.model.GridModel;
import powergrid.model.GridSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Окно «Потребитель»: датчики и управление выбранным потребителем
public class ConsumerWindow extends Stage implements GridListener {

    private record Item(int id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }

    private final GridModel ctrl;
    private final ComboBox<Item> chooser = new ComboBox<>();
    private final LevelIndicator powerInd = new LevelIndicator(0, 100, 0, 0, 80, 100, "Вт");
    private final LevelIndicator paramInd = new LevelIndicator(0, 100, 0, 0, 100, 100, "");
    private final SwingNode powerNode = UiUtil.swing(powerInd);
    private final SwingNode paramNode = UiUtil.swing(paramInd);
    private final Label paramTitle = new Label(" ");
    private final Label state = new Label(" ");
    private final ToggleButton onButton = new ToggleButton("Вкл/Выкл");
    private final Spinner<Double> powerSpinner = UiUtil.doubleSpinner(100, 0, 10000, 10);
    private final Button remove = new Button("Отключить от сети");

    private List<Integer> knownIds = new ArrayList<>();
    private int configuredId = -1;
    private double configuredPower = -1;
    private boolean updating = false;

    public ConsumerWindow(GridModel ctrl) {
        this.ctrl = ctrl;
        setTitle("Потребитель");

        chooser.setMaxWidth(Double.MAX_VALUE);
        chooser.setOnAction(e -> {
            if (!updating) {
                configuredId = -1; // перенастроить датчики под выбранный потребитель
                refresh(ctrl.getSnapshot());
            }
        });
        onButton.setOnAction(e -> {
            Item it = chooser.getValue();
            if (it != null) {
                ctrl.setConsumerOn(it.id(), onButton.isSelected());
            }
        });
        powerSpinner.valueProperty().addListener((o, was, v) -> {
            Item it = chooser.getValue();
            if (it != null && !updating) {
                ctrl.setConsumerPower(it.id(), v);
            }
        });
        remove.setOnAction(e -> {
            Item it = chooser.getValue();
            if (it != null) {
                ctrl.removeConsumer(it.id());
            }
        });

        paramNode.managedProperty().bind(paramNode.visibleProperty());
        VBox p1 = new VBox(new Label("  Мощность"), powerNode);
        VBox p2 = new VBox(paramTitle, paramNode);
        HBox sensors = new HBox(p1, p2);
        HBox.setHgrow(p1, Priority.ALWAYS);
        HBox.setHgrow(p2, Priority.ALWAYS);

        VBox controls = new VBox(6, state, onButton, new Label("Мощность, Вт:"), powerSpinner, remove);
        controls.setPadding(new Insets(8));

        BorderPane root = new BorderPane();
        root.setTop(chooser);
        root.setCenter(sensors);
        root.setBottom(controls);
        setScene(new Scene(root, 320, 480));

        refresh(ctrl.getSnapshot());
        ctrl.addListener(this);
        setOnHidden(e -> ctrl.removeListener(this));
    }

    @Override
    public void onUpdate(GridSnapshot s) {
        Platform.runLater(() -> refresh(s));
    }

    @Override
    public void onEvent(GridEvent e) {
        // события в этом окне не отображаются
    }

    private void refresh(GridSnapshot s) {
        updating = true;
        try {
            // список потребителей в выпадающем списке
            List<Integer> ids = new ArrayList<>();
            for (ConsumerInfo c : s.consumers()) {
                ids.add(c.id());
            }
            if (!ids.equals(knownIds)) {
                Item selected = chooser.getValue();
                List<Item> items = new ArrayList<>();
                Item toSelect = null;
                for (ConsumerInfo c : s.consumers()) {
                    Item it = new Item(c.id(), c.name());
                    items.add(it);
                    if (selected != null && selected.id() == c.id()) {
                        toSelect = it;
                    }
                }
                chooser.getItems().setAll(items);
                if (toSelect == null && !items.isEmpty()) {
                    toSelect = items.get(0);
                }
                chooser.setValue(toSelect);
                knownIds = ids;
                configuredId = -1;
            }
            Item sel = chooser.getValue();
            ConsumerInfo c = sel == null ? null : s.findConsumer(sel.id());
            boolean has = c != null;
            onButton.setDisable(!has);
            powerSpinner.setDisable(!has);
            remove.setDisable(!has);
            if (!has) {
                state.setText("Нет подключённых потребителей");
                return;
            }
            if (configuredId != c.id() || configuredPower != c.ratedPower()) {
                configure(c);
            }
            double gridPower = c.gridPower();
            UiUtil.onSwing(() -> powerInd.setValue(gridPower));
            Map.Entry<String, Double> p = c.params().isEmpty() ? null : c.params().entrySet().iterator().next();
            if (p != null) {
                double paramValue = p.getValue();
                UiUtil.onSwing(() -> paramInd.setValue(paramValue));
            }
            state.setText("Состояние: " + UiUtil.stateText(c));
            onButton.setSelected(c.on());
        } finally {
            updating = false;
        }
    }

    // Настройка диапазонов и зон датчиков под тип выбранного потребителя
    private void configure(ConsumerInfo c) {
        configuredId = c.id();
        configuredPower = c.ratedPower();
        double rated = Math.max(c.ratedPower(), 10);
        UiUtil.onSwing(() -> {
            powerInd.setRange(0, rated * 1.6);
            powerInd.setZones(0, 0, rated * 1.2, rated * 1.5);
            powerInd.clearHistory();
        });
        powerSpinner.getValueFactory().setValue(c.ratedPower());
        if (c.params().isEmpty()) {
            paramTitle.setText("  (нет датчика)");
            paramNode.setVisible(false);
        } else {
            String key = c.params().keySet().iterator().next();
            paramTitle.setText("  " + key);
            paramNode.setVisible(true);
            boolean kettle = c.type() == ConsumerType.KETTLE;
            UiUtil.onSwing(() -> {
                paramInd.setRange(0, 100);
                if (kettle) {
                    paramInd.setZones(0, 0, 70, 95);      // перегрев воды
                } else {
                    paramInd.setZones(10, 30, 100, 100);  // низкий заряд батареи
                }
                paramInd.clearHistory();
            });
        }
    }
}
