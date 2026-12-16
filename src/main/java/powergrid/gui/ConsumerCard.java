package powergrid.gui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import powergrid.model.ConsumerInfo;
import powergrid.model.GridCommands;

//Карточка потребителя на главном окне: состояние и элементы управления
class ConsumerCard extends VBox {

    private final int id;
    private final Label state = new Label();
    private final Label power = new Label();
    private final Label params = new Label();
    private final ToggleButton onButton = new ToggleButton("Вкл/Выкл");

    ConsumerCard(GridCommands ctrl, ConsumerInfo info) {
        super(2);
        this.id = info.id();
        setPadding(new Insets(6));
        Label title = new Label(info.name());
        title.setFont(Font.font(null, FontWeight.BOLD, 13));

        Spinner<Double> spinner = UiUtil.doubleSpinner(info.ratedPower(), 0, 10000, 10);
        spinner.valueProperty().addListener((o, was, v) -> ctrl.setConsumerPower(id, v));
        HBox powerRow = new HBox(4, new Label("Мощность, Вт:"), spinner);

        onButton.setOnAction(e -> ctrl.setConsumerOn(id, onButton.isSelected()));
        Button remove = new Button("Отключить");
        remove.setOnAction(e -> ctrl.removeConsumer(id));
        HBox buttons = new HBox(4, onButton, remove);

        for (Label l : new Label[]{title, state, power, params}) {
            l.setMaxWidth(Double.MAX_VALUE);
        }
        getChildren().addAll(title, state, power, params, powerRow, buttons);
        VBox.setVgrow(params, Priority.ALWAYS);
        update(info);
    }

    int getConsumerId() {
        return id;
    }

    void update(ConsumerInfo c) {
        state.setText("Состояние: " + UiUtil.stateText(c));
        power.setText(String.format("Потребление из сети: %.0f Вт", c.gridPower()));
        params.setText(UiUtil.paramsText(c));
        onButton.setSelected(c.on());
        Color color = !c.voltage() ? Color.rgb(210, 50, 50)
                : (c.gridPower() > 0 ? Color.rgb(60, 170, 60) : Color.GRAY);
        setBorder(new Border(new BorderStroke(color, BorderStrokeStyle.SOLID, CornerRadii.EMPTY,
                new BorderWidths(2))));
    }
}
