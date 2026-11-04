package fciac.gui;

import fciac.db.Database;
import fciac.service.CsvImporter;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The main window: a header, a row of navigation pills, and one page per view. */
final class MainFrame extends JFrame {
    private final Services services = new Services();
    private final List<Reloadable> screens = new ArrayList<>();
    private final Map<String, Chrome.Pill> pills = new LinkedHashMap<>();
    private final ButtonGroup pillGroup = new ButtonGroup();
    private final JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 10));
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Chrome.Chip teamsChip = new Chrome.Chip("teams");
    private final Chrome.Chip gamesChip = new Chrome.Chip("games");
    private final Chrome.Chip playersChip = new Chrome.Chip("players");
    private final LeadersPanel leaders = new LeadersPanel(services);
    private String current;

    MainFrame() {
        super("FCIAC Football");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        getContentPane().setBackground(Theme.BG);
        setLayout(new BorderLayout());

        nav.setBackground(Theme.BG);
        nav.setBorder(new CompoundBorder(new MatteBorder(0, 0, 1, 0, Theme.LINE), new EmptyBorder(0, 20, 0, 20)));
        content.setBackground(Theme.BG);
        JPanel top = new JPanel(new BorderLayout());
        top.add(header(), BorderLayout.NORTH);
        top.add(nav, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);

        addPage("Standings", new StandingsPanel(services));
        addPage("Rankings", new RankingsPanel(services, this::reloadAll));
        addPage("Trends", new TrendsPanel(services));
        addPage("Rosters", new RostersPanel(services, this::reloadAll));
        addPage("Player Search", new SearchPanel(services));
        addPage("Leaders", leaders);
        addPage("Games", new GamesPanel(services));
        addPage("Matchup", new MatchupPanel(services));
        addPage("Head-to-Head", new HeadToHeadPanel(services));
        show("Standings");

        setJMenuBar(menuBar());
        setSize(1180, 780);
        setMinimumSize(new Dimension(980, 640));
        setLocationRelativeTo(null);
        reloadAll();
    }

    /** Titles of the pages you can currently open, in order. */
    List<String> titles() {
        List<String> out = new ArrayList<>();
        pills.forEach((t, p) -> { if (p.isVisible()) out.add(t); });
        return out;
    }

    void show(String title) {
        Chrome.Pill p = pills.get(title);
        if (p == null || !p.isVisible()) title = "Standings";
        current = title;
        pills.get(title).setSelected(true);
        cards.show(content, title);
    }

    private void addPage(String title, JPanel page) {
        Chrome.Pill pill = new Chrome.Pill(title);
        pill.addActionListener(e -> show(title));
        pillGroup.add(pill);
        pills.put(title, pill);
        nav.add(pill);
        content.add(page, title);
        screens.add((Reloadable) page);
    }

    private JComponent header() {
        JPanel bar = new Chrome.Header(new BorderLayout(20, 0));
        bar.setBorder(new EmptyBorder(18, 28, 21, 28));

        JLabel title = new JLabel("FCIAC Football");
        title.setFont(Theme.font(Font.BOLD, 30f));
        title.setForeground(Color.WHITE);
        JLabel sub = new JLabel("Standings, rosters, ratings and matchup predictions");
        sub.setFont(Theme.font(Font.PLAIN, 13f));
        sub.setForeground(new Color(0xC3CADB));
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(title);
        text.add(Box.createVerticalStrut(3));
        text.add(sub);
        bar.add(text, BorderLayout.WEST);

        Chrome.IconButton mode = new Chrome.IconButton(Theme.dark ? Chrome.Glyph.MOON : Chrome.Glyph.SUN,
                Theme.dark ? "Switch to light mode" : "Switch to dark mode");
        mode.addActionListener(e -> restyle(() -> Theme.setDark(!Theme.dark)));
        Chrome.IconButton colors = new Chrome.IconButton(Chrome.Glyph.PALETTE, "Choose a color theme");
        JPopupMenu colorMenu = new JPopupMenu();
        addColorItems(colorMenu);
        colors.addActionListener(e -> colorMenu.show(colors, 0, colors.getHeight() + 4));

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        right.add(teamsChip);
        right.add(gamesChip);
        right.add(playersChip);
        right.add(Box.createHorizontalStrut(8));
        right.add(mode);
        right.add(colors);
        JPanel wrap = new JPanel(new GridBagLayout());
        wrap.setOpaque(false);
        wrap.add(right);
        bar.add(wrap, BorderLayout.EAST);
        return bar;
    }

    private JMenuBar menuBar() {
        JMenuBar mb = new JMenuBar();
        JMenu file = new JMenu("File");
        JMenuItem games = new JMenuItem("Import games from CSV…");
        JMenuItem players = new JMenuItem("Import players from CSV…");
        JMenuItem sample = new JMenuItem("Start over with sample data");
        JMenuItem real = new JMenuItem("Start over with FCIAC teams and CSV files…");
        games.addActionListener(e -> importGames());
        players.addActionListener(e -> importPlayers());
        sample.addActionListener(e -> startOver(false));
        real.addActionListener(e -> startOver(true));
        file.add(games);
        file.add(players);
        file.addSeparator();
        file.add(sample);
        file.add(real);
        mb.add(file);
        mb.add(viewMenu());
        return mb;
    }

    // ---------- look: light/dark and colors ----------

    private JMenu viewMenu() {
        JMenu view = new JMenu("View");
        ButtonGroup mode = new ButtonGroup();
        JRadioButtonMenuItem light = new JRadioButtonMenuItem("Light mode", !Theme.dark);
        JRadioButtonMenuItem dark = new JRadioButtonMenuItem("Dark mode", Theme.dark);
        mode.add(light);
        mode.add(dark);
        light.addActionListener(e -> restyle(() -> Theme.setDark(false)));
        dark.addActionListener(e -> restyle(() -> Theme.setDark(true)));
        view.add(light);
        view.add(dark);
        view.addSeparator();
        addColorItems(view);
        return view;
    }

    /** The color-theme choices, shared by the View menu and the palette button in the header. */
    private void addColorItems(JComponent menu) {
        ButtonGroup colors = new ButtonGroup();
        for (Theme.Palette p : Theme.PALETTES) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(p.name(), Theme.swatch(p.header(), p.accent()),
                    p.name().equals(Theme.paletteName));
            colors.add(item);
            item.addActionListener(e -> restyle(() -> Theme.setPalette(p)));
            menu.add(item);
        }
        JRadioButtonMenuItem custom = new JRadioButtonMenuItem("Custom color…", "Custom".equals(Theme.paletteName));
        colors.add(custom);
        custom.addActionListener(e -> {
            Color c = JColorChooser.showDialog(this, "Choose an accent color", Theme.ACCENT);
            if (c != null) restyle(() -> Theme.setCustomAccent(c));
            else custom.setSelected(false);
        });
        menu.add(custom);
    }

    /** Applies a new look by opening a fresh window in the same spot, on the same page. */
    private void restyle(Runnable change) {
        String page = current;
        Rectangle bounds = getBounds();
        change.run();
        GuiApp.lookAndFeel();
        MainFrame next = new MainFrame();
        next.setBounds(bounds);
        if (page != null) next.show(page);
        next.setVisible(true);
        dispose();
    }

    // ---------- imports ----------

    private File choose(String title) {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle(title);
        fc.setFileFilter(new FileNameExtensionFilter("CSV files", "csv"));
        Path dir = GuiApp.findImportDir();
        if (dir != null) fc.setCurrentDirectory(dir.toFile());
        return fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile() : null;
    }

    private void importGames() {
        File f = choose("Choose the games CSV");
        if (f == null) return;
        Ui.run(this, () -> {
            int n = new CsvImporter().importGames(f.toPath());
            reloadAll();
            JOptionPane.showMessageDialog(this, "Imported " + n + " games.");
        });
    }

    private void importPlayers() {
        File f = choose("Choose the players CSV");
        if (f == null) return;
        Ui.run(this, () -> {
            int n = new CsvImporter().importPlayers(f.toPath());
            reloadAll();
            JOptionPane.showMessageDialog(this, "Imported " + n + " players.");
        });
    }

    private void startOver(boolean real) {
        int ok = JOptionPane.showConfirmDialog(this,
                "This replaces everything currently in the app. Continue?", "Start over",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        Ui.run(this, () -> {
            if (!real) {
                Database.reset("/db/seed.sql");
            } else {
                Database.reset("/db/teams.sql");
                importGames();
                importPlayers();
            }
            reloadAll();
        });
    }

    // ---------- refresh ----------

    void reloadAll() {
        try {
            for (Reloadable r : screens) r.reload();
            updateSummary();
        } catch (SQLException | RuntimeException e) {
            Ui.error(this, e);
        }
    }

    private void updateSummary() throws SQLException {
        int statRows, teams, games, players;
        try (Connection c = Database.connect(); Statement st = c.createStatement()) {
            teams = count(st, "teams");
            games = count(st, "games");
            players = count(st, "players");
            statRows = count(st, "player_game_stats");
        }
        teamsChip.set(String.valueOf(teams));
        gamesChip.set(String.valueOf(games));
        playersChip.set(String.valueOf(players));
        // The Leaders page only appears once there are per-game player stats to show.
        pills.get("Leaders").setVisible(statRows > 0);
        nav.revalidate();
        if (statRows == 0 && "Leaders".equals(current)) show("Standings");
    }

    // table names here are fixed strings, never user input
    private static int count(Statement st, String table) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
