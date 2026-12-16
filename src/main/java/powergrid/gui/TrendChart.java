package powergrid.gui;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import powergrid.trends.TrendPoint;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

//Визуализация трендов заданного набора параметров за заданный период

class TrendChart extends Pane {

    private static final Color[] COLORS = {
            Color.rgb(0, 90, 200), Color.rgb(200, 60, 40), Color.rgb(30, 150, 60),
            Color.rgb(150, 60, 170), Color.rgb(230, 140, 0), Color.rgb(0, 150, 160),
            Color.rgb(110, 110, 110), Color.rgb(180, 120, 60)};

    private final Canvas canvas = new Canvas();
    private Map<String, List<TrendPoint>> data = new LinkedHashMap<>();
    private double period = 300;

    TrendChart() {
        canvas.setManaged(false);
        getChildren().add(canvas);
        setPrefSize(640, 420);
    }

    void setData(Map<String, List<TrendPoint>> data, double period) {
        this.data = data;
        this.period = period;
        repaint();
    }

    @Override
    protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        repaint();
    }

    private void repaint() {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setFill(Color.WHITE);
        g.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        int n = data.size();
        int left = 45, right = 15, bottom = 30;
        int top = 10 + 16 * Math.min(n, COLORS.length);
        int w = (int) canvas.getWidth() - left - right, h = (int) canvas.getHeight() - top - bottom;
        if (w <= 10 || h <= 10) {
            return;
        }
        double tMax = -Double.MAX_VALUE;
        for (List<TrendPoint> s : data.values()) {
            if (!s.isEmpty()) {
                tMax = Math.max(tMax, s.get(s.size() - 1).t());
            }
        }
        if (tMax == -Double.MAX_VALUE) {
            g.setFill(Color.GRAY);
            g.fillText("Нет данных. Выберите параметры и нажмите «Старт»", left, top + 20);
            return;
        }
        double tMin = Math.max(0, tMax - period);

        g.setLineWidth(1);
        g.setStroke(Color.rgb(225, 225, 225));
        for (int i = 0; i <= 5; i++) {
            int y = top + h * i / 5;
            int x = left + w * i / 5;
            g.strokeLine(left, y, left + w, y);
            g.strokeLine(x, top, x, top + h);
        }
        g.setStroke(Color.BLACK);
        g.strokeRect(left, top, w, h);
        g.setFill(Color.BLACK);
        for (int i = 0; i <= 5; i++) {
            g.fillText(String.format("%d%%", 100 - 20 * i), 5, top + h * i / 5 + 4);
            g.fillText(String.format("%.0f", tMin + period * i / 5), left + w * i / 5 - 12, top + h + 15);
        }

        int idx = 0;
        for (Map.Entry<String, List<TrendPoint>> e : data.entrySet()) {
            Color color = COLORS[idx % COLORS.length];
            double vMin = Double.MAX_VALUE, vMax = -Double.MAX_VALUE, last = 0;
            for (TrendPoint p : e.getValue()) {
                if (p.t() >= tMin) {
                    vMin = Math.min(vMin, p.value());
                    vMax = Math.max(vMax, p.value());
                    last = p.value();
                }
            }
            if (vMin != Double.MAX_VALUE) {
                double range = vMax - vMin;
                int px = 0, py = 0;
                boolean first = true;
                g.setStroke(color);
                for (TrendPoint p : e.getValue()) {
                    if (p.t() < tMin) {
                        continue;
                    }
                    int x = left + (int) ((p.t() - tMin) / period * w);
                    double norm = range < 1e-9 ? 0.5 : (p.value() - vMin) / range;
                    int y = top + h - (int) (norm * h);
                    if (!first) {
                        g.strokeLine(px, py, x, y);
                    }
                    px = x;
                    py = y;
                    first = false;
                }
            }
            if (idx < COLORS.length) {
                g.setFill(color);
                g.fillRect(left, 6 + 16 * idx, 10, 10);
                g.setFill(Color.BLACK);
                String info = vMin == Double.MAX_VALUE ? "нет данных"
                        : String.format("[%.1f ... %.1f], последнее %.1f", vMin, vMax, last);
                g.fillText(e.getKey() + "  " + info, left + 16, 16 + 16 * idx);
            }
            idx++;
        }
    }
}
