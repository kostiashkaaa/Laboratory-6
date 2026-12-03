package soccer.gui;

import soccer.game.FieldConfig;
import soccer.game.GameState;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Поле с игроками и мячом. Переход между двумя состояниями рисуется плавно:
 * {@link #animate} задаёт начало и конец, {@link #setProgress} — долю пройденного пути.
 */
final class FieldPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    static final Color TEAM_A = new Color(0xD8, 0x3A, 0x3A);
    static final Color TEAM_B = new Color(0x2F, 0x6F, 0xD6);
    private static final Color GRASS_1 = new Color(0x3E, 0x8E, 0x41);
    private static final Color GRASS_2 = new Color(0x48, 0x9C, 0x4B);
    private static final Color LINE = new Color(255, 255, 255, 170);

    private transient FieldConfig cfg;
    private transient GameState from;
    private transient GameState to;
    private double t = 1.0;
    /** Игрок, внёсший мяч в ворота на этом переходе, или -1. */
    private int goalPlayer = -1;
    private String banner;
    private Color bannerColor = Color.DARK_GRAY;
    private String[] labels = new String[0];

    FieldPanel() {
        setPreferredSize(new Dimension(640, 460));
        setBackground(new Color(0x1F, 0x2A, 0x22));
    }

    /** Статичная позиция. ballOwner = -1 — мяч не показывается. */
    void show(FieldConfig cfg, GameState s, String[] playerLabels) {
        this.cfg = cfg;
        this.from = s.copy();
        this.to = s.copy();
        this.t = 1.0;
        this.goalPlayer = -1;
        this.banner = null;
        this.labels = playerLabels.clone();
        repaint();
    }

    void animate(GameState from, GameState to, int goalPlayer, String banner, Color bannerColor) {
        this.from = from.copy();
        this.to = to.copy();
        this.goalPlayer = goalPlayer;
        this.banner = banner;
        this.bannerColor = bannerColor;
        this.t = 0.0;
        repaint();
    }

    void setProgress(double t) {
        this.t = Math.max(0.0, Math.min(1.0, t));
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        if (cfg == null) return;
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth(), h = getHeight();
        int cols = cfg.width + 2; // плюс столбцы ворот слева и справа
        double cs = Math.min((w - 40.0) / cols, (h - 40.0) / cfg.height);
        double ox = (w - cols * cs) / 2 + cs; // левый край поля
        double oy = (h - cfg.height * cs) / 2;

        // газон полосами по столбцам
        for (int c = 0; c < cfg.width; c++) {
            g.setColor(c % 2 == 0 ? GRASS_1 : GRASS_2);
            g.fill(new java.awt.geom.Rectangle2D.Double(ox + c * cs, oy, cs, cfg.height * cs));
        }
        // ворота команды — те, которые она защищает: левые — ворота B (в них забивает A), правые — ворота A
        drawGoal(g, ox - cs, oy, cs, TEAM_B, "B");
        drawGoal(g, ox + cfg.width * cs, oy, cs, TEAM_A, "A");
        // сетка и разметка
        g.setColor(LINE);
        g.setStroke(new BasicStroke(1f));
        for (int c = 0; c <= cfg.width; c++) {
            g.draw(new java.awt.geom.Line2D.Double(ox + c * cs, oy, ox + c * cs, oy + cfg.height * cs));
        }
        for (int r = 0; r <= cfg.height; r++) {
            g.draw(new java.awt.geom.Line2D.Double(ox, oy + r * cs, ox + cfg.width * cs, oy + r * cs));
        }
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(3f));
        g.draw(new java.awt.geom.Rectangle2D.Double(ox, oy, cfg.width * cs, cfg.height * cs));

        double e = t * t * (3 - 2 * t); // плавный старт и остановка
        int n = cfg.numPlayers();
        Point2D.Double[] at = new Point2D.Double[n];
        for (int p = 0; p < n; p++) {
            Point2D.Double a = center(from.pos[p], ox, oy, cs);
            Point2D.Double b = center(to.pos[p], ox, oy, cs);
            if (p == goalPlayer) {
                b = new Point2D.Double(ox + (cfg.scoringCol(cfg.teamOf(p)) + 0.5) * cs, b.y);
            }
            at[p] = new Point2D.Double(a.x + (b.x - a.x) * e, a.y + (b.y - a.y) * e);
        }
        double r = cs * 0.34;
        for (int p = 0; p < n; p++) {
            Color c = cfg.teamOf(p) == FieldConfig.TEAM_A ? TEAM_A : TEAM_B;
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new java.awt.geom.Ellipse2D.Double(at[p].x - r + 3, at[p].y - r + 4, 2 * r, 2 * r));
            g.setColor(c);
            g.fill(new java.awt.geom.Ellipse2D.Double(at[p].x - r, at[p].y - r, 2 * r, 2 * r));
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2.5f));
            g.draw(new java.awt.geom.Ellipse2D.Double(at[p].x - r, at[p].y - r, 2 * r, 2 * r));
            g.setFont(getFont().deriveFont(Font.BOLD, (float) Math.max(11, cs * 0.24)));
            FontMetrics fm = g.getFontMetrics();
            String name = cfg.playerName(p);
            g.drawString(name, (float) (at[p].x - fm.stringWidth(name) / 2.0),
                    (float) (at[p].y + fm.getAscent() / 2.0 - 2));
            if (p < labels.length && labels[p] != null) {
                g.setFont(getFont().deriveFont(Font.PLAIN, (float) Math.max(10, cs * 0.14)));
                fm = g.getFontMetrics();
                g.setColor(new Color(255, 255, 255, 220));
                g.drawString(labels[p], (float) (at[p].x - fm.stringWidth(labels[p]) / 2.0),
                        (float) (at[p].y - r - 4));
            }
        }

        // мяч: у владельца; при смене владельца перелетает от прежнего к новому
        if (to.ballOwner >= 0) {
            Point2D.Double b = at[to.ballOwner];
            if (from.ballOwner >= 0 && from.ballOwner != to.ballOwner) {
                Point2D.Double a = at[from.ballOwner];
                b = new Point2D.Double(a.x + (b.x - a.x) * e, a.y + (b.y - a.y) * e);
            }
            double br = cs * 0.13;
            double bx = b.x + r * 0.72, by = b.y + r * 0.72;
            g.setColor(Color.WHITE);
            g.fill(new java.awt.geom.Ellipse2D.Double(bx - br, by - br, 2 * br, 2 * br));
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new java.awt.geom.Ellipse2D.Double(bx - br, by - br, 2 * br, 2 * br));
            g.fill(new java.awt.geom.Ellipse2D.Double(bx - br * 0.4, by - br * 0.4, br * 0.8, br * 0.8));
        }

        if (banner != null && t >= 0.6) {
            g.setFont(getFont().deriveFont(Font.BOLD, (float) Math.max(18, cs * 0.42)));
            FontMetrics fm = g.getFontMetrics();
            int bw = fm.stringWidth(banner) + 40, bh = fm.getHeight() + 16;
            double bx = (w - bw) / 2.0, by = oy + cfg.height * cs / 2.0 - bh / 2.0;
            g.setColor(new Color(bannerColor.getRed(), bannerColor.getGreen(), bannerColor.getBlue(), 225));
            g.fill(new RoundRectangle2D.Double(bx, by, bw, bh, 18, 18));
            g.setColor(Color.WHITE);
            g.drawString(banner, (float) (bx + 20), (float) (by + 8 + fm.getAscent()));
        }
        g.dispose();
    }

    private void drawGoal(Graphics2D g, double x, double oy, double cs, Color team, String name) {
        double y = oy + cfg.goalTop * cs;
        double gh = (cfg.goalBottom - cfg.goalTop + 1) * cs;
        g.setColor(new Color(team.getRed(), team.getGreen(), team.getBlue(), 90));
        g.fill(new java.awt.geom.Rectangle2D.Double(x, y, cs, gh));
        g.setColor(new Color(255, 255, 255, 60)); // сетка ворот
        g.setStroke(new BasicStroke(1f));
        for (double d = 8; d < cs; d += 8) g.draw(new java.awt.geom.Line2D.Double(x + d, y, x + d, y + gh));
        for (double d = 8; d < gh; d += 8) g.draw(new java.awt.geom.Line2D.Double(x, y + d, x + cs, y + d));
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(3f));
        g.draw(new java.awt.geom.Rectangle2D.Double(x, y, cs, gh));
        g.setFont(getFont().deriveFont(Font.BOLD, 12f));
        String s = "ворота " + name;
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, (float) (x + (cs - fm.stringWidth(s)) / 2), (float) (y - 6));
    }

    private Point2D.Double center(int cell, double ox, double oy, double cs) {
        return new Point2D.Double(ox + (cfg.col(cell) + 0.5) * cs, oy + (cfg.row(cell) + 0.5) * cs);
    }
}
