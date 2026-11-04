package fciac.gui;

import fciac.db.Database;
import fciac.service.CsvImporter;

import javax.swing.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Desktop app entry point. Double-click the jar (or run this class) and a window opens.
 * The database lives in ~/.fciac-football/ so it works no matter where the app is launched from.
 */
public class GuiApp {

    public static void main(String[] args) {
        System.setProperty("apple.awt.application.name", "FCIAC Football");
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        if (System.getenv("DB_PATH") == null) {
            Database.setPath(Path.of(System.getProperty("user.home"), ".fciac-football", "fciac.db").toString());
        }
        SwingUtilities.invokeLater(GuiApp::start);
    }

    private static void start() {
        lookAndFeel();
        if (!Database.exists() && !firstRun()) {
            System.exit(0);
        }
        Database.migrate();   // adds newer tables to a database made by an older version of the app
        new MainFrame().setVisible(true);
    }

    /** Modern flat look (light or dark) if FlatLaf is bundled, otherwise the computer's native look. */
    static void lookAndFeel() {
        try {
            try {
                // FlatLaf's own accent color, so focus rings, checkboxes and selections match the theme
                Class.forName("com.formdev.flatlaf.FlatLaf")
                        .getMethod("setGlobalExtraDefaults", java.util.Map.class)
                        .invoke(null, java.util.Map.of("@accentColor",
                                String.format("#%06X", Theme.ACCENT.getRGB() & 0xFFFFFF)));
            } catch (Exception ignored) {
                // an older FlatLaf without this call just keeps its default accent
            }
            UIManager.setLookAndFeel(Theme.dark ? "com.formdev.flatlaf.FlatDarkLaf" : "com.formdev.flatlaf.FlatLightLaf");
            UIManager.put("Button.arc", 12);
            UIManager.put("Component.arc", 12);
            UIManager.put("TextComponent.arc", 12);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.thumbInsets", new java.awt.Insets(2, 2, 2, 2));
            UIManager.put("TabbedPane.tabHeight", 40);
            UIManager.put("TabbedPane.tabInsets", new java.awt.Insets(0, 18, 0, 18));
            UIManager.put("TabbedPane.underlineColor", Theme.ACCENT);
            UIManager.put("TabbedPane.inactiveUnderlineColor", Theme.ACCENT);
            UIManager.put("TabbedPane.selectedForeground", Theme.TITLE);
            UIManager.put("TabbedPane.background", Theme.BG);
            UIManager.put("Panel.background", Theme.BG);
        } catch (Exception flatLafMissing) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // the default look is fine
            }
            if (Theme.dark) basicDarkColors();
        }
    }

    /** Dark colors for the plain Java look, used only when FlatLaf is not available. */
    private static void basicDarkColors() {
        for (String k : new String[]{"Panel.background", "OptionPane.background", "TabbedPane.background",
                "CheckBox.background", "Label.background", "RadioButtonMenuItem.background", "MenuItem.background",
                "Menu.background", "MenuBar.background", "PopupMenu.background", "Viewport.background"}) {
            UIManager.put(k, Theme.BG);
        }
        for (String k : new String[]{"Label.foreground", "CheckBox.foreground", "OptionPane.messageForeground",
                "TabbedPane.foreground", "MenuItem.foreground", "Menu.foreground", "RadioButtonMenuItem.foreground",
                "MenuBar.foreground", "TextField.foreground", "ComboBox.foreground", "Spinner.foreground",
                "List.foreground", "Button.foreground"}) {
            UIManager.put(k, Theme.TEXT);
        }
        for (String k : new String[]{"TextField.background", "ComboBox.background", "Spinner.background",
                "FormattedTextField.background", "List.background", "Button.background", "ScrollPane.background"}) {
            UIManager.put(k, Theme.CARD);
        }
    }

    /** Asks where the data should come from the very first time the app opens. */
    private static boolean firstRun() {
        Path dir = findImportDir();
        List<String> options = new ArrayList<>();
        if (dir != null) options.add("Load FCIAC data");
        options.add("Choose CSV files…");
        options.add("Use sample data");
        options.add("Quit");

        String message = "Welcome to FCIAC Football!\n\nThere is no data yet. Where should it come from?"
                + (dir != null ? "\n\nFound your game and player files in:\n" + dir : "");
        int pick = JOptionPane.showOptionDialog(null, message, "FCIAC Football", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, options.toArray(), options.get(0));
        if (pick < 0) return false;
        String chosen = options.get(pick);

        try {
            switch (chosen) {
                case "Load FCIAC data" -> loadReal(dir.resolve("games.csv").toFile(), dir.resolve("players.csv").toFile());
                case "Choose CSV files…" -> {
                    File games = chooseFile("Choose the games CSV", dir);
                    if (games == null) return false;
                    File players = chooseFile("Choose the players CSV", dir);
                    if (players == null) return false;
                    loadReal(games, players);
                }
                case "Use sample data" -> Database.create("/db/seed.sql");
                default -> { return false; }
            }
            return true;
        } catch (Exception e) {
            Database.deleteFile();   // so the welcome screen shows again next time
            Ui.error(null, e);
            return false;
        }
    }

    private static void loadReal(File games, File players) throws Exception {
        Database.create("/db/teams.sql");
        CsvImporter importer = new CsvImporter();
        importer.importGames(games.toPath());
        importer.importPlayers(players.toPath());
    }

    private static File chooseFile(String title, Path startIn) {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle(title);
        if (startIn != null) fc.setCurrentDirectory(startIn.toFile());
        return fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile() : null;
    }

    /** Looks for an "import" folder holding games.csv and players.csv near the app or the working directory. */
    static Path findImportDir() {
        List<Path> candidates = new ArrayList<>();
        candidates.add(Path.of("import").toAbsolutePath());
        try {
            Path where = Path.of(GuiApp.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path p = Files.isDirectory(where) ? where : where.getParent();
            for (int i = 0; p != null && i < 6; i++, p = p.getParent()) candidates.add(p.resolve("import"));
        } catch (Exception ignored) {
            // fall through to the other guesses
        }
        candidates.add(Path.of(System.getProperty("user.home"), "IdeaProjects", "fciac-football", "import"));
        for (Path c : candidates) {
            if (Files.isRegularFile(c.resolve("games.csv")) && Files.isRegularFile(c.resolve("players.csv"))) return c;
        }
        return null;
    }
}
