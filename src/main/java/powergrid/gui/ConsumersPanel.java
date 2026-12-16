package powergrid.gui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;

//GUI с динамической разметкой: переменное количество однотипных элементов(карточек потребителей), раскладка пересчитывается при изменении размера окна
public class ConsumersPanel extends ScrollPane {

    private final AutoGridPane grid = new AutoGridPane(250, 190, 10);

    public ConsumersPanel() {
        grid.setPadding(new Insets(10));
        setContent(grid);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setPrefViewportWidth(540);
        setPrefViewportHeight(400);
    }

    public void add(Node card) {
        grid.getChildren().add(card);
    }

    public void remove(Node card) {
        grid.getChildren().remove(card);
    }
}
