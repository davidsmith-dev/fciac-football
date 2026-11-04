package fciac.gui;

import javax.swing.*;
import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.prefs.Preferences;

/**
 * Colors, fonts and the round team badges used across the app.
 * The colors are not constants: the View menu can switch light/dark mode and pick a color theme,
 * and the choice is remembered between launches (java.util.prefs).
 */
final class Theme {
    /** A named pair of colors: the header bar and the accent (highlights, bars, underline). */
    record Palette(String name, int header, int accent) {}

    static final List<Palette> PALETTES = List.of(
            new Palette("Navy & Gold", 0x14213D, 0xFCA311),
            new Palette("Royal Blue", 0x0B2A5B, 0x4DA3FF),
            new Palette("Forest", 0x10301F, 0x3DD68C),
            new Palette("Crimson", 0x3A0D16, 0xF0536A),
            new Palette("Violet", 0x2A1456, 0xB388FF),
            new Palette("Slate & Orange", 0x1F2937, 0xFF7A1A));

    static boolean dark;
    static String paletteName;     // a palette name, or "Custom"
    static Color HEADER, ACCENT, BG, CARD, TEXT, MUTED, LINE, STRIPE, SELECT, TITLE;

    private static final Preferences PREFS = Preferences.userNodeForPackage(Theme.class);
    private static final Map<String, Icon> BADGES = new HashMap<>();

    static {
        Palette p = PALETTES.get(0);
        boolean d = false;
        int header = p.header(), accent = p.accent();
        String name = p.name();
        try {
            d = PREFS.getBoolean("dark", false);
            header = PREFS.getInt("header", header);
            accent = PREFS.getInt("accent", accent);
            name = PREFS.get("palette", name);
        } catch (RuntimeException ignored) {
            // preferences unavailable: use the defaults
        }
        apply(d, header, accent, name);
    }

    private Theme() {}

    /** Recomputes every color from the three choices, without saving anything. */
    private static void apply(boolean isDark, int header, int accent, String name) {
        dark = isDark;
        paletteName = name;
        HEADER = new Color(isDark ? mix(header, 0x000000, 0.35) : header);
        ACCENT = new Color(accent);
        if (isDark) {
            BG = new Color(0x10141F);
            CARD = new Color(0x182033);
            TEXT = new Color(0xE8ECF5);
            MUTED = new Color(0x98A2B8);
            LINE = new Color(0x2B3550);
            STRIPE = new Color(0x1C2538);
            TITLE = Color.WHITE;
            SELECT = new Color(mix(accent, 0x182033, 0.72));
        } else {
            BG = new Color(0xF4F6FA);
            CARD = Color.WHITE;
            TEXT = new Color(0x1B2130);
            MUTED = new Color(0x6B7385);
            LINE = new Color(0xE3E7EF);
            STRIPE = new Color(0xF8F9FC);
            TITLE = new Color(0x14213D);
            SELECT = new Color(mix(accent, 0xFFFFFF, 0.82));
        }
    }

    /** Switches the look and remembers it. */
    static void choose(boolean isDark, int header, int accent, String name) {
        apply(isDark, header, accent, name);
        try {
            PREFS.putBoolean("dark", isDark);
            PREFS.putInt("header", header);
            PREFS.putInt("accent", accent);
            PREFS.put("palette", name);
        } catch (RuntimeException ignored) {
            // not being able to remember is fine
        }
    }

    static void setDark(boolean isDark) {
        choose(isDark, HEADER_RAW(), ACCENT.getRGB() & 0xFFFFFF, paletteName);
    }

    static void setPalette(Palette p) {
        choose(dark, p.header(), p.accent(), p.name());
    }

    /** A custom accent color; the header becomes a deep shade of the same color. */
    static void setCustomAccent(Color c) {
        int rgb = c.getRGB() & 0xFFFFFF;
        choose(dark, mix(rgb, 0x000000, 0.78), rgb, "Custom");
    }

    private static int HEADER_RAW() {
        for (Palette p : PALETTES) if (p.name().equals(paletteName)) return p.header();
        return mix(ACCENT.getRGB() & 0xFFFFFF, 0x000000, 0.78);
    }

    /** Blends two RGB colors: 0 = all a, 1 = all b. */
    static int mix(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** The accent, brightened if needed so it stays readable on the dark header bar. */
    static Color accentOnHeader() {
        float[] hsb = Color.RGBtoHSB(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), null);
        return hsb[2] >= 0.7f ? ACCENT : Color.getHSBColor(hsb[0], Math.min(hsb[1], 0.75f), 0.85f);
    }

    static Font font(int style, float size) {
        Font base = UIManager.getFont("Label.font");
        if (base == null) base = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        return base.deriveFont(style, size);
    }

    /** Every team gets its own steady color, picked from its name. */
    static Color teamColor(String name) {
        int h = Math.abs(name.hashCode() % 360);
        return Color.getHSBColor(h / 360f, 0.58f, dark ? 0.72f : 0.62f);
    }

    static String initials(String name) {
        String[] words = name.trim().split("\\s+");
        if (words.length >= 2) {
            return ("" + firstLetter(words[0]) + firstLetter(words[1])).toUpperCase();
        }
        String w = words[0];
        return (w.length() >= 2 ? w.substring(0, 2) : w).toUpperCase();
    }

    private static char firstLetter(String w) {
        for (char c : w.toCharArray()) if (Character.isLetter(c)) return c;
        return '?';
    }

    static Icon badge(String teamName, int size) {
        return BADGES.computeIfAbsent(teamName + "|" + size + "|" + dark, k -> new BadgeIcon(teamName, size));
    }

    /** A small filled square used in menus to preview a color theme. */
    static Icon swatch(int rgbHeader, int rgbAccent) {
        return new Icon() {
            @Override public int getIconWidth()  { return 30; }
            @Override public int getIconHeight() { return 16; }

            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(rgbHeader));
                g2.fillRoundRect(x, y, 30, 16, 8, 8);
                g2.setColor(new Color(rgbAccent));
                g2.fillOval(x + 17, y + 3, 10, 10);
                g2.dispose();
            }
        };
    }

    /** A colored circle with the team's initials inside. */
    static final class BadgeIcon implements Icon {
        private final String name;
        private final int size;

        BadgeIcon(String name, int size) {
            this.name = name;
            this.size = size;
        }

        @Override public int getIconWidth()  { return size; }
        @Override public int getIconHeight() { return size; }

        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(teamColor(name));
            g2.fillOval(x, y, size, size);
            g2.setColor(Color.WHITE);
            g2.setFont(font(Font.BOLD, size * 0.38f));
            FontMetrics fm = g2.getFontMetrics();
            String text = initials(name);
            g2.drawString(text, x + (size - fm.stringWidth(text)) / 2,
                    y + (size - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}
