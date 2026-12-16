package powergrid.gui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import powergrid.model.ConsumerInfo;
import powergrid.model.ConsumerType;
import powergrid.model.GridEvent;
import powergrid.model.GridListener;
import powergrid.model.GridModel;
import powergrid.model.GridSnapshot;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

//Главное окно. Получает модель (контроллер), передаёт ссылку на неё
//создаваемым окнам
public class MainWindow extends Stage implements GridListener {

    private final GridModel ctrl;
    private final ConsumersPanel panel = new ConsumersPanel();
    private final Map<Integer, ConsumerCard> cards = new HashMap<>();
    private final Label status = new Label(" ");
    private final CheckBox mains = new CheckBox("Сеть включена");

    public MainWindow(GridModel ctrl) {
        this.ctrl = ctrl;
        setTitle("Система потребителей электроэнергии");

        //добавление потребителя
        ComboBox<ConsumerType> typeBox = new ComboBox<>();
        typeBox.getItems().addAll(ConsumerType.values());
        typeBox.setValue(ConsumerType.KETTLE);
        TextField nameField = new TextField();
        nameField.setPrefColumnCount(10);
        Spinner<Double> powerSpinner = UiUtil.doubleSpinner(ConsumerType.KETTLE.defaultPower(), 0, 10000, 10);
        typeBox.valueProperty().addListener((o, was, type) -> powerSpinner.getValueFactory().setValue(type.defaultPower()));
        Button add = new Button("Подключить");
        add.setOnAction(e -> ctrl.addConsumer(typeBox.getValue(), nameField.getText(), powerSpinner.getValue()));

        HBox row1 = new HBox(8, new Label("Тип:"), typeBox, new Label("Имя:"), nameField,
                new Label("Мощность, Вт:"), powerSpinner, add);

        //сеть и время
        mains.setSelected(true);
        mains.setOnAction(e -> ctrl.setGridOn(mains.isSelected()));
        Spinner<Double> scale = UiUtil.doubleSpinner(10, 1, 1000, 1);
        scale.valueProperty().addListener((o, was, v) -> ctrl.setTimeScale(v));

        HBox row2 = new HBox(8, mains, new Label("Ускорение времени, ×:"), scale,
                windowButton("Окно сети", () -> new GridWindow(ctrl)),
                windowButton("Окно потребителя", () -> new ConsumerWindow(ctrl)),
                windowButton("Окно трендов", () -> new TrendsWindow(ctrl)));
        for (HBox row : new HBox[]{row1, row2}) {
            row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            row.setPadding(new Insets(4, 8, 4, 8));
        }

        status.setPadding(new Insets(4, 8, 4, 8));
        BorderPane root = new BorderPane();
        root.setTop(new VBox(row1, row2));
        root.setCenter(panel);
        root.setBottom(status);
        setScene(new Scene(root, 900, 600));

        ctrl.addListener(this);
        setOnCloseRequest(e -> {
            ctrl.removeListener(this);
            ctrl.stop();
            Platform.exit();
        });
    }

    // Кнопка открытия нового окна; число экземпляров окон не ограничено
    private Button windowButton(String text, Supplier<Stage> factory) {
        Button b = new Button(text);
        b.setOnAction(e -> factory.get().show());
        return b;
    }

    @Override
    public void onUpdate(GridSnapshot s) {
        Platform.runLater(() -> refresh(s));
    }

    @Override
    public void onEvent(GridEvent e) {
        // журнал событий ведётся в окне сети
    }

    private void refresh(GridSnapshot s) {
        // добавление и удаление карточек: число элементов переменное
        Set<Integer> present = new HashSet<>();
        for (ConsumerInfo c : s.consumers()) {
            present.add(c.id());
            ConsumerCard card = cards.get(c.id());
            if (card == null) {
                card = new ConsumerCard(ctrl, c);
                cards.put(c.id(), card);
                panel.add(card);
            } else {
                card.update(c);
            }
        }
        for (var it = cards.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (!present.contains(e.getKey())) {
                panel.remove(e.getValue());
                it.remove();
            }
        }
        mains.setSelected(s.gridOn());
        status.setText(String.format("Модельное время: %.0f с   |   Суммарная мощность: %.0f Вт из %.0f Вт   |   %s",
                s.simTime(), s.totalPower(), s.powerLimit(),
                s.gridOn() ? "сеть включена" : "СЕТЬ ОТКЛЮЧЕНА"));
    }
}
