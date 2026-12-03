package soccer.gui;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * График обучения: по горизонтали — пройдено шагов обучения, по вертикали — процент побед
 * против случайной стратегии в контрольном тесте. Одна линия — одна обученная стратегия.
 */
final class LearningChart extends JPanel {
    private static final long serialVersionUID = 1L;

    private transient List<Trainer.Curve> curves = new ArrayList<>();

    LearningChart() {
        setBackground(Color.WHITE);
    }

    void setCurves(List<Trainer.Curve> curves) {
        this.curves = new ArrayList<>(curves);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (curves.isEmpty()) {
            g.setColor(Color.GRAY);
            g.drawString("Нажмите «Обучить» — здесь появится кривая обучения.", 30, getHeight() / 2);
            g.dispose();
            return;
        }
        int left = 60, right = getWidth() - 35, top = 20, bottom = getHeight() - 45;
        long maxSteps = curves.get(0).steps;
        Color grid = new Color(0xE6, 0xE6, 0xE6);

        // сетка: по вертикали 0..100 %, по горизонтали 0..все шаги
        for (int pct = 0; pct <= 100; pct += 25) {
            int y = y(pct, top, bottom);
            g.setColor(grid);
            g.drawLine(left, y, right, y);
            g.setColor(Color.DARK_GRAY);
            g.drawString(pct + "%", left - 40, y + 4);
        }
        for (int i = 0; i <= 4; i++) {
            long step = maxSteps * i / 4;
            int x = x(step, maxSteps, left, right);
            g.setColor(grid);
            g.drawLine(x, top, x, bottom);
            g.setColor(Color.DARK_GRAY);
            String s = formatSteps(step);
            g.drawString(s, x - g.getFontMetrics().stringWidth(s) / 2, bottom + 16);
        }
        g.drawString("шагов обучения против случайной стратегии", (left + right) / 2 - 130, bottom + 36);

        // уровень случайной стратегии
        g.setColor(Color.GRAY);
        g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{5f, 5f}, 0f));
        int y50 = y(50, top, bottom);
        g.drawLine(left, y50, right, y50);
        g.drawString("50% — уровень случайной стратегии", right - 230, y50 - 5);

        // линии и легенда (легенда внизу справа: обученные линии идут у верхнего края)
        int lx = right - 260, ly = bottom - 18 * curves.size() - 4;
        g.setColor(new Color(255, 255, 255, 230));
        g.fillRect(lx - 8, ly - 16, 268, 18 * curves.size() + 8);
        g.setStroke(new BasicStroke(2.5f));
        for (Trainer.Curve c : curves) {
            List<double[]> pts = c.points();
            g.setColor(c.color);
            for (int i = 0; i < pts.size(); i++) {
                int px = x((long) pts.get(i)[0], maxSteps, left, right), py = y(pts.get(i)[1], top, bottom);
                g.fillOval(px - 3, py - 3, 6, 6);
                if (i > 0) {
                    g.drawLine(x((long) pts.get(i - 1)[0], maxSteps, left, right), y(pts.get(i - 1)[1], top, bottom),
                            px, py);
                }
            }
            g.fillRect(lx, ly - 5, 18, 4);
            g.setColor(Color.BLACK);
            String last = pts.isEmpty() ? "" : String.format(Locale.ROOT, " — %.1f%%", pts.get(pts.size() - 1)[1]);
            g.drawString(c.label + last, lx + 25, ly);
            ly += 18;
        }
        g.dispose();
    }

    private static int x(long step, long maxSteps, int left, int right) {
        return left + (int) Math.round((right - left) * (double) step / maxSteps);
    }

    private static int y(double pct, int top, int bottom) {
        return bottom - (int) Math.round((bottom - top) * pct / 100.0);
    }

    private static String formatSteps(long n) {
        if (n >= 1_000_000) return String.format(Locale.ROOT, "%.1f млн", n / 1e6).replace(".0 ", " ");
        if (n >= 1_000) return String.format(Locale.ROOT, "%.0f тыс.", n / 1e3);
        return Long.toString(n);
    }
}
