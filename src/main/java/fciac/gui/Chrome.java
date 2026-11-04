package fciac.gui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** The hand-painted pieces that give the window its modern look: header, stat chips, icon buttons, nav pills. */
final class Chrome {
    private Chrome() {}

    private static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    /** Text color that stays readable on top of the accent color. */
    static Color onAccent() {
        Color a = Theme.ACCENT;
        double lum = (0.299 * a.getRed() + 0.587 * a.getGreen() + 0.114 * a.getBlue()) / 255.0;
        return lum > 0.6 ? new Color(0x14213D) : Color.WHITE;
    }

    /** The top bar: a soft gradient from the header color toward the accent, with an accent line underneath. */
    static final class Header extends JPanel {
        Header(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            Color end = new Color(Theme.mix(Theme.HEADER.getRGB() & 0xFFFFFF, Theme.ACCENT.getRGB() & 0xFFFFFF, 0.24));
            g2.setPaint(new GradientPaint(0, 0, Theme.HEADER, getWidth(), getHeight(), end));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setColor(Theme.ACCENT);
            g2.fillRect(0, getHeight() - 3, getWidth(), 3);
            g2.dispose();
        }
    }

    /** A little stat tile on the header: a big number over a small caption. */
    static final class Chip extends JComponent {
        private final String caption;
        private String value = "-";

        Chip(String caption) {
            this.caption = caption;
            setPreferredSize(new Dimension(96, 52));
        }

        void set(String value) {
            this.value = value;
            repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            int w = getWidth(), h = getHeight();
            g2.setColor(new Color(255, 255, 255, 26));
            g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 16, 16));
            g2.setColor(new Color(255, 255, 255, 40));
            g2.draw(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 16, 16));
            g2.setFont(Theme.font(Font.BOLD, 20f));
            g2.setColor(Theme.accentOnHeader());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(value, (w - fm.stringWidth(value)) / 2, 24);
            g2.setFont(Theme.font(Font.PLAIN, 11f));
            g2.setColor(new Color(0xC3CADB));
            fm = g2.getFontMetrics();
            g2.drawString(caption, (w - fm.stringWidth(caption)) / 2, 42);
            g2.dispose();
        }
    }

    enum Glyph { SUN, MOON, PALETTE }

    /** A round translucent button on the header with a drawn icon (so it looks the same on every computer). */
    static final class IconButton extends JButton {
        private final Glyph glyph;
        private boolean hover;

        IconButton(Glyph glyph, String tip) {
            this.glyph = glyph;
            setToolTipText(tip);
            setPreferredSize(new Dimension(44, 44));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            int w = getWidth(), h = getHeight();
            g2.setColor(new Color(255, 255, 255, hover ? 52 : 26));
            g2.fillOval(0, 0, w - 1, h - 1);
            g2.setColor(new Color(255, 255, 255, 45));
            g2.drawOval(0, 0, w - 1, h - 1);
            double cx = w / 2.0, cy = h / 2.0;
            switch (glyph) {
                case SUN -> {
                    g2.setColor(Color.WHITE);
                    g2.fill(new Ellipse2D.Double(cx - 5, cy - 5, 10, 10));
                    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI / 4 * i;
                        g2.drawLine((int) Math.round(cx + Math.cos(a) * 8), (int) Math.round(cy + Math.sin(a) * 8),
                                (int) Math.round(cx + Math.cos(a) * 11), (int) Math.round(cy + Math.sin(a) * 11));
                    }
                }
                case MOON -> {
                    Area moon = new Area(new Ellipse2D.Double(cx - 8, cy - 8, 16, 16));
                    moon.subtract(new Area(new Ellipse2D.Double(cx - 2, cy - 11, 15, 15)));
                    g2.setColor(Color.WHITE);
                    g2.fill(moon);
                }
                case PALETTE -> {
                    g2.setColor(Theme.accentOnHeader());
                    g2.fill(new Ellipse2D.Double(cx - 8, cy - 8, 16, 16));
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(2f));
                    g2.draw(new Ellipse2D.Double(cx - 8, cy - 8, 16, 16));
                }
            }
            g2.dispose();
        }
    }

    /** One navigation button in the pill bar under the header. */
    static final class Pill extends JToggleButton {
        private boolean hover;

        Pill(String text) {
            super(text);
            setFont(Theme.font(Font.BOLD, 13.5f));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            return new Dimension(fm.stringWidth(getText()) + 34, 36);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            int w = getWidth(), h = getHeight();
            if (isSelected()) {
                g2.setColor(Theme.ACCENT);
                g2.fillRoundRect(0, 0, w, h, h, h);
                g2.setColor(onAccent());
            } else {
                if (hover) {
                    g2.setColor(Theme.SELECT);
                    g2.fillRoundRect(0, 0, w, h, h, h);
                }
                g2.setColor(hover ? Theme.TEXT : Theme.MUTED);
            }
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(getText(), (w - fm.stringWidth(getText())) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}
