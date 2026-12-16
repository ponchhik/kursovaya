package powergrid.tests;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;

// Построение графика одной величины от времени и сохранение в PNG
final class ChartPng {

    private ChartPng() {
    }

    static void save(File file, String title, String yLabel, List<double[]> points,
                     double ref, String refLabel) throws IOException {
        int w = 800, h = 450, left = 70, right = 30, top = 50, bottom = 55;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);

        double tMin = Double.MAX_VALUE, tMax = -Double.MAX_VALUE;
        double vMin = Double.MAX_VALUE, vMax = -Double.MAX_VALUE;
        for (double[] p : points) {
            tMin = Math.min(tMin, p[0]);
            tMax = Math.max(tMax, p[0]);
            vMin = Math.min(vMin, p[1]);
            vMax = Math.max(vMax, p[1]);
        }
        if (!Double.isNaN(ref)) {
            vMin = Math.min(vMin, ref);
            vMax = Math.max(vMax, ref);
        }
        if (tMax - tMin < 1e-9) {
            tMax = tMin + 1;
        }
        if (vMax - vMin < 1e-9) {
            vMax = vMin + 1;
        }
        double pad = (vMax - vMin) * 0.08;
        vMin -= pad;
        vMax += pad;

        int pw = w - left - right, ph = h - top - bottom;
        g.setFont(new Font("SansSerif", Font.PLAIN, 12));
        // сетка и подписи осей
        for (int i = 0; i <= 5; i++) {
            int y = top + ph * i / 5;
            g.setColor(new Color(225, 225, 225));
            g.drawLine(left, y, left + pw, y);
            g.setColor(Color.BLACK);
            g.drawString(String.format("%.1f", vMax - (vMax - vMin) * i / 5), 8, y + 4);
            int x = left + pw * i / 5;
            g.setColor(new Color(225, 225, 225));
            g.drawLine(x, top, x, top + ph);
            g.setColor(Color.BLACK);
            g.drawString(String.format("%.0f", tMin + (tMax - tMin) * i / 5), x - 10, top + ph + 18);
        }
        g.setColor(Color.BLACK);
        g.drawRect(left, top, pw, ph);
        g.drawString("Модельное время, с", left + pw / 2 - 50, h - 12);
        g.drawString(yLabel, 8, top - 12);
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        g.drawString(title, left, 24);
        g.setFont(new Font("SansSerif", Font.PLAIN, 12));

        // опорная линия (ожидаемое значение / предел)
        if (!Double.isNaN(ref)) {
            int y = top + (int) ((vMax - ref) / (vMax - vMin) * ph);
            g.setColor(new Color(200, 0, 0));
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    10f, new float[]{6f, 4f}, 0f));
            g.drawLine(left, y, left + pw, y);
            g.drawString(refLabel, left + 6, y - 5);
        }
        // кривая
        g.setStroke(new BasicStroke(2f));
        g.setColor(new Color(0, 90, 200));
        int px = 0, py = 0;
        boolean first = true;
        for (double[] p : points) {
            int x = left + (int) ((p[0] - tMin) / (tMax - tMin) * pw);
            int y = top + (int) ((vMax - p[1]) / (vMax - vMin) * ph);
            if (!first) {
                g.drawLine(px, py, x, y);
            }
            px = x;
            py = y;
            first = false;
        }
        g.dispose();
        ImageIO.write(img, "png", file);
    }
}
