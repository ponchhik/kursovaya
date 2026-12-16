package powergrid.gui;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

/*Индикатор уровня с зонами нормального уровня (зелёный),
 * предупреждения (жёлтый) и аварии (красный). Вертикальная полоска имеет высоту,
 * пропорциональную значению, и цвет, зависящий от диапазона
 */
public class LevelIndicator extends JPanel {

    private static final int MAX_HISTORY = 1000;
    private static final Color GREEN = new Color(60, 170, 60);
    private static final Color YELLOW = new Color(235, 190, 30);
    private static final Color RED = new Color(210, 50, 50);

    private double min, max;
    private double alarmLow, warnLow, warnHigh, alarmHigh;
    private final String unit;
    private double value;
    private final List<Double> history = new ArrayList<>();

    private final NextValueListener source;
    private final int periodMs;
    private Timer timer;

    public LevelIndicator(double min, double max, double alarmLow, double warnLow,
                          double warnHigh, double alarmHigh, String unit) {
        this(min, max, alarmLow, warnLow, warnHigh, alarmHigh, unit, null, 0);
    }

    // через каждые periodMs миллисекунд индикатор запрашивает очередное значение у слушателя
    public LevelIndicator(double min, double max, double alarmLow, double warnLow,
                          double warnHigh, double alarmHigh, String unit,
                          NextValueListener source, int periodMs) {
        this.unit = unit;
        this.source = source;
        this.periodMs = periodMs;
        this.value = min;
        setRange(min, max);
        setZones(alarmLow, warnLow, warnHigh, alarmHigh);
        setPreferredSize(new Dimension(120, 260));
    }

    public void setRange(double min, double max) {
        this.min = min;
        this.max = max;
        repaint();
    }

    public void setZones(double alarmLow, double warnLow, double warnHigh, double alarmHigh) {
        this.alarmLow = alarmLow;
        this.warnLow = warnLow;
        this.warnHigh = warnHigh;
        this.alarmHigh = alarmHigh;
        repaint();
    }

    //Устанавливает новое значение и добавляет его в накопленные данные
    public void setValue(double v) {
        value = v;
        history.add(v);
        if (history.size() > MAX_HISTORY) {
            history.remove(0);
        }
        repaint();
    }

    public double getValue() {
        return value;
    }

    // Накопленные значения
    public List<Double> getHistory() {
        return new ArrayList<>(history);
    }

    public void clearHistory() {
        history.clear();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (source != null && timer == null) {
            timer = new Timer(periodMs, e -> setValue(source.nextValue()));
            timer.start();
        }
    }

    @Override
    public void removeNotify() {
        if (timer != null) {
            timer.stop();
            timer = null;
        }
        super.removeNotify();
    }

    private Color zoneColor(double v) {
        if (v < alarmLow || v > alarmHigh) {
            return RED;
        }
        if (v < warnLow || v > warnHigh) {
            return YELLOW;
        }
        return GREEN;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int top = 28, bottom = getHeight() - 10;
        int h = bottom - top;
        int barX = 50, barW = 30;
        if (h <= 0 || max <= min) {
            return;
        }

        // полоса зон справа от шкалы
        double[] pts = {min, alarmLow, warnLow, warnHigh, alarmHigh, max};
        for (int i = 0; i < pts.length - 1; i++) {
            double a = Math.max(min, Math.min(max, pts[i]));
            double b = Math.max(min, Math.min(max, pts[i + 1]));
            if (b > a) {
                int ya = yOf(a, top, h), yb = yOf(b, top, h);
                g.setColor(zoneColor((a + b) / 2));
                g.fillRect(barX + barW + 4, yb, 8, ya - yb);
            }
        }
        // рамка и полоска значения
        g.setColor(Color.BLACK);
        g.drawRect(barX, top, barW, h);
        double clamped = Math.max(min, Math.min(max, value));
        int y = yOf(clamped, top, h);
        g.setColor(zoneColor(value));
        g.fillRect(barX + 1, y, barW - 1, bottom - y);

        // шкала: границы зон
        g.setStroke(new BasicStroke(1f));
        g.setFont(getFont().deriveFont(10f));
        FontMetrics fm = g.getFontMetrics();
        for (double p : pts) {
            if (p < min || p > max) {
                continue;
            }
            int yy = yOf(p, top, h);
            g.setColor(Color.DARK_GRAY);
            g.drawLine(barX - 4, yy, barX, yy);
            String s = fmt(p);
            g.drawString(s, barX - 6 - fm.stringWidth(s), yy + 4);
        }
        // текущее значение
        g.setColor(Color.BLACK);
        g.setFont(getFont().deriveFont(java.awt.Font.BOLD, 12f));
        g.drawString(fmt(value) + " " + unit, 6, 18);
    }

    private int yOf(double v, int top, int h) {
        return top + h - (int) Math.round((v - min) / (max - min) * h);
    }

    private static String fmt(double v) {
        return Math.abs(v) >= 100 ? String.format("%.0f", v) : String.format("%.1f", v);
    }
}
