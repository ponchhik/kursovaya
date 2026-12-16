package powergrid.gui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.Pane;

/*Панель с динамической раскладкой: ячейки одинакового размера,
 * число столбцов автоматически определяется по ширине панели.*/
public class AutoGridPane extends Pane {

    private final double cellW, cellH, gap;

    public AutoGridPane(double cellW, double cellH, double gap) {
        this.cellW = cellW;
        this.cellH = cellH;
        this.gap = gap;
    }

    private int columns(double width) {
        Insets in = getInsets();
        double w = width - in.getLeft() - in.getRight();
        return Math.max(1, (int) ((w + gap) / (cellW + gap)));
    }

    @Override
    protected void layoutChildren() {
        Insets in = getInsets();
        int cols = columns(getWidth());
        int i = 0;
        for (Node c : getManagedChildren()) {
            double x = in.getLeft() + (i % cols) * (cellW + gap);
            double y = in.getTop() + (i / cols) * (cellH + gap);
            c.resizeRelocate(x, y, cellW, cellH);
            i++;
        }
    }

    @Override
    protected double computePrefWidth(double height) {
        Insets in = getInsets();
        return in.getLeft() + in.getRight() + cellW;
    }

    @Override
    protected double computePrefHeight(double width) {
        Insets in = getInsets();
        int cols = columns(width < 0 ? getWidth() : width);
        int n = getManagedChildren().size();
        int rows = Math.max(1, (n + cols - 1) / cols);
        return in.getTop() + in.getBottom() + rows * (cellH + gap);
    }
}
