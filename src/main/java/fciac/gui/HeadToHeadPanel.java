package fciac.gui;

import fciac.model.Game;
import fciac.model.Team;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.*;
import java.util.List;

/** Pick two teams: every game they played each other, the series record, and the average margin. */
final class HeadToHeadPanel extends JPanel implements Reloadable {
    private final Services s;
    private final JComboBox<Team> teamA = new JComboBox<>();
    private final JComboBox<Team> teamB = new JComboBox<>();
    private final JButton swap = new JButton("Swap");
    private final JCheckBox fciacOnly = new JCheckBox("FCIAC teams only");

    private final Tile record = new Tile("SERIES RECORD");
    private final Tile margin = new Tile("AVERAGE MARGIN");
    private final Tile played = new Tile("GAMES PLAYED");

    private final DefaultTableModel gameModel = Ui.model("Season", "Week", "Home", "Away", "Score", "Winner", "Margin");
    private final JPanel gamesCard;
    private final CardLayout gamesCards = new CardLayout();
    private final JPanel gamesStack = new JPanel(gamesCards);
    private final JLabel emptyGames = new JLabel("", SwingConstants.CENTER);

    private final DefaultTableModel commonModel = Ui.model("Opponent", "A", "B", "Edge");
    private final JTable commonTable;
    private final JLabel commonNote = Ui.muted(" ");

    private Set<String> rosterTeams = Set.of();
    private boolean loading;

    HeadToHeadPanel(Services s) {
        this.s = s;
        setLayout(new BorderLayout());
        JPanel page = Ui.page();

        teamA.setRenderer(Ui.teamRenderer());
        teamB.setRenderer(Ui.teamRenderer());
        teamA.setPrototypeDisplayValue(new Team(0, "Fairfield Ludlowe  ", "", null));
        teamB.setPrototypeDisplayValue(new Team(0, "Fairfield Ludlowe  ", "", null));
        fciacOnly.setOpaque(false);
        page.add(Ui.controls(null, Ui.label("Team"), teamA, Ui.label("vs"), teamB, swap, fciacOnly),
                BorderLayout.NORTH);

        JPanel tiles = new JPanel(new GridLayout(1, 3, 14, 0));
        tiles.setOpaque(false);
        tiles.add(record);
        tiles.add(margin);
        tiles.add(played);

        JTable games = Ui.table(gameModel);
        games.setAutoCreateRowSorter(false);
        Ui.col(games, 0, SwingConstants.CENTER, false, 70);
        Ui.col(games, 1, SwingConstants.CENTER, false, 60);
        Ui.col(games, 2, SwingConstants.LEFT, true, 200);
        Ui.col(games, 3, SwingConstants.LEFT, true, 200);
        Ui.col(games, 4, SwingConstants.CENTER, false, 90);
        Ui.col(games, 5, SwingConstants.LEFT, true, 200);
        Ui.col(games, 6, SwingConstants.RIGHT, false, 80);

        emptyGames.setFont(Theme.font(Font.PLAIN, 14f));
        emptyGames.setForeground(Theme.MUTED);
        gamesStack.setOpaque(false);
        gamesStack.add(Ui.tableCard(games), "table");
        gamesStack.add(emptyGames, "empty");
        gamesCard = Ui.card(gamesStack);

        commonTable = Ui.table(commonModel);
        commonTable.setAutoCreateRowSorter(false);
        Ui.col(commonTable, 0, SwingConstants.LEFT, true, 260);
        Ui.col(commonTable, 1, SwingConstants.RIGHT, false, 140);
        Ui.col(commonTable, 2, SwingConstants.RIGHT, false, 140);
        Ui.col(commonTable, 3, SwingConstants.RIGHT, false, 200);

        JPanel upper = new JPanel();
        upper.setOpaque(false);
        upper.setLayout(new BoxLayout(upper, BoxLayout.Y_AXIS));
        tiles.setAlignmentX(LEFT_ALIGNMENT);
        upper.add(tiles);
        upper.add(Box.createVerticalStrut(16));
        upper.add(section("Games between these teams"));
        gamesCard.setAlignmentX(LEFT_ALIGNMENT);
        upper.add(gamesCard);
        upper.add(Box.createVerticalStrut(16));
        upper.add(section("Common opponents"));
        commonNote.setAlignmentX(LEFT_ALIGNMENT);
        commonNote.setBorder(new EmptyBorder(0, 2, 8, 0));
        upper.add(commonNote);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(upper, BorderLayout.NORTH);
        body.add(Ui.tableCard(commonTable), BorderLayout.CENTER);
        page.add(body, BorderLayout.CENTER);
        add(page);

        teamA.addActionListener(e -> { if (!loading) Ui.run(this, this::refresh); });
        teamB.addActionListener(e -> { if (!loading) Ui.run(this, this::refresh); });
        swap.addActionListener(e -> {
            Object a = teamA.getSelectedItem();
            loading = true;
            teamA.setSelectedItem(teamB.getSelectedItem());
            teamB.setSelectedItem(a);
            loading = false;
            Ui.run(this, this::refresh);
        });
        fciacOnly.addActionListener(e -> Ui.run(this, () -> fillTeams(false)));
    }

    private static JLabel section(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.BOLD, 15f));
        l.setForeground(Theme.TEXT);
        l.setBorder(new EmptyBorder(0, 2, 8, 0));
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    @Override public void reload() throws SQLException {
        rosterTeams = s.teams.namesWithRosters();
        boolean mixed = !rosterTeams.isEmpty() && rosterTeams.size() < s.teams.findAll().size();
        fciacOnly.setEnabled(!rosterTeams.isEmpty());
        fciacOnly.setSelected(mixed);
        fillTeams(true);
    }

    private void fillTeams(boolean pickDefaults) throws SQLException {
        Team keepA = (Team) teamA.getSelectedItem(), keepB = (Team) teamB.getSelectedItem();
        List<Team> list = new ArrayList<>();
        for (Team t : s.teams.findAll()) {
            if (fciacOnly.isSelected() && !rosterTeams.contains(t.name())) continue;
            list.add(t);
        }
        loading = true;
        try {
            teamA.setModel(new DefaultComboBoxModel<>(list.toArray(new Team[0])));
            teamB.setModel(new DefaultComboBoxModel<>(list.toArray(new Team[0])));
            Team a = find(list, keepA), b = find(list, keepB);
            if (a == null || b == null || a.id() == b.id()) {
                // Start with Brien McMahon against the first opponent they played, so there is something to see.
                a = list.stream().filter(t -> t.name().equals("Brien McMahon")).findFirst()
                        .orElse(list.isEmpty() ? null : list.get(0));
                b = null;
                if (a != null) {
                    for (Game g : s.games.findForTeam(a.id())) {
                        int other = g.homeId() == a.id() ? g.awayId() : g.homeId();
                        for (Team t : list) if (t.id() == other && b == null) b = t;
                    }
                    if (b == null) for (Team t : list) if (t.id() != a.id() && b == null) b = t;
                }
            }
            if (a != null) teamA.setSelectedItem(a);
            if (b != null) teamB.setSelectedItem(b);
        } finally {
            loading = false;
        }
        refresh();
    }

    private static Team find(List<Team> list, Team want) {
        if (want == null) return null;
        for (Team t : list) if (t.id() == want.id()) return t;
        return null;
    }

    // ---------- the answer ----------

    private void refresh() throws SQLException {
        gameModel.setRowCount(0);
        commonModel.setRowCount(0);
        Team a = (Team) teamA.getSelectedItem(), b = (Team) teamB.getSelectedItem();
        if (a == null || b == null || a.id() == b.id()) {
            record.set("-", "Pick two different teams");
            margin.set("-", " ");
            played.set("-", " ");
            emptyGames.setText("Pick two different teams above.");
            gamesCards.show(gamesStack, "empty");
            sizeGames(0);
            commonNote.setText(" ");
            return;
        }

        // ---- direct games (one SQL query: games JOIN teams JOIN teams) ----
        List<Game> direct = s.games.headToHead(a.id(), b.id());
        int winsA = 0, winsB = 0, ties = 0;
        double totalMargin = 0;
        for (Game g : direct) {
            int sa = scoreOf(g, a.id()), sb = scoreOf(g, b.id());
            totalMargin += sa - sb;
            if (sa > sb) winsA++; else if (sb > sa) winsB++; else ties++;
            String winner = sa > sb ? a.name() : sb > sa ? b.name() : "Tie";
            gameModel.addRow(new Object[]{g.season(), g.week(), g.homeName(), g.awayName(),
                    g.homeScore() + " - " + g.awayScore(), winner.equals("Tie") ? "" : winner, Math.abs(sa - sb)});
        }
        if (direct.isEmpty()) {
            record.set("No games", a.name() + " and " + b.name() + " have not met");
            margin.set("-", "no direct games");
            played.set("0", "in this data");
            emptyGames.setText(a.name() + " and " + b.name() + " have not played each other in this data. "
                    + "See common opponents below.");
            gamesCards.show(gamesStack, "empty");
            sizeGames(0);
        } else {
            String lead = winsA > winsB ? a.name() : winsB > winsA ? b.name() : null;
            record.set(winsA + " - " + winsB + (ties > 0 ? " - " + ties : ""),
                    lead == null ? "Series is tied" : lead + " leads");
            double avg = totalMargin / direct.size();
            margin.set(Math.abs(avg) < 0.05 ? "Even" : String.format("%.1f", Math.abs(avg)),
                    Math.abs(avg) < 0.05 ? "points per game" : (avg > 0 ? a.name() : b.name()) + " by, per game");
            played.set(String.valueOf(direct.size()), direct.size() == 1 ? "meeting" : "meetings");
            gamesCards.show(gamesStack, "table");
            sizeGames(direct.size());
        }

        // ---- common opponents ----
        Map<Integer, List<Integer>> marginsA = marginsByOpponent(s.games.findForTeam(a.id()), a.id());
        Map<Integer, List<Integer>> marginsB = marginsByOpponent(s.games.findForTeam(b.id()), b.id());
        Map<Integer, String> names = new HashMap<>();
        for (Team t : s.teams.findAll()) names.put(t.id(), t.name());

        List<Object[]> rows = new ArrayList<>();
        double edgeSum = 0;
        for (Integer opp : marginsA.keySet()) {
            if (opp == a.id() || opp == b.id() || !marginsB.containsKey(opp)) continue;
            double ma = avg(marginsA.get(opp)), mb = avg(marginsB.get(opp));
            edgeSum += ma - mb;
            rows.add(new Object[]{names.get(opp), signed(ma), signed(mb), edgeText(ma - mb, a, b)});
        }
        rows.sort(Comparator.comparing(r -> (String) r[0]));
        for (Object[] r : rows) commonModel.addRow(r);

        commonTable.getColumnModel().getColumn(1).setHeaderValue(a.name() + " margin");
        commonTable.getColumnModel().getColumn(2).setHeaderValue(b.name() + " margin");
        commonTable.getTableHeader().repaint();
        if (rows.isEmpty()) {
            commonNote.setText(a.name() + " and " + b.name() + " have no opponents in common.");
        } else {
            double edge = edgeSum / rows.size();
            commonNote.setText(Math.abs(edge) < 0.05
                    ? "Against " + rows.size() + " shared opponents, the two teams are even."
                    : String.format("Against %d shared opponent%s, %s did better by %.1f points per game on average.",
                    rows.size(), rows.size() == 1 ? "" : "s", edge > 0 ? a.name() : b.name(), Math.abs(edge)));
        }
    }

    private static int scoreOf(Game g, int teamId) {
        return g.homeId() == teamId ? g.homeScore() : g.awayScore();
    }

    /** opponent id -> this team's score margin in each game against them (positive = this team won). */
    private static Map<Integer, List<Integer>> marginsByOpponent(List<Game> games, int teamId) {
        Map<Integer, List<Integer>> out = new LinkedHashMap<>();
        for (Game g : games) {
            boolean home = g.homeId() == teamId;
            int opp = home ? g.awayId() : g.homeId();
            int m = home ? g.homeScore() - g.awayScore() : g.awayScore() - g.homeScore();
            out.computeIfAbsent(opp, k -> new ArrayList<>()).add(m);
        }
        return out;
    }

    private static double avg(List<Integer> xs) {
        return xs.stream().mapToInt(Integer::intValue).average().orElse(0);
    }

    private static String signed(double v) {
        String t = Math.abs(v - Math.rint(v)) < 0.05 ? String.valueOf((int) Math.rint(v)) : String.format("%.1f", v);
        return v > 0 ? "+" + t : t;
    }

    private static String edgeText(double diff, Team a, Team b) {
        if (Math.abs(diff) < 0.05) return "Even";
        return (diff > 0 ? a.name() : b.name()) + " +" + String.format("%.1f", Math.abs(diff)).replace(".0", "");
    }

    /** Keeps the games card just tall enough for its rows. */
    private void sizeGames(int rows) {
        int h = rows == 0 ? 84 : Math.min(250, 80 + 34 * rows);
        gamesCard.setPreferredSize(new Dimension(10, h));
        gamesCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
        gamesCard.revalidate();
        gamesCard.repaint();
    }

    /** A rounded stat tile: small caption, big value, small detail line. */
    private static final class Tile extends JPanel {
        private final JLabel caption = new JLabel();
        private final JLabel value = new JLabel(" ");
        private final JLabel detail = new JLabel(" ");

        Tile(String title) {
            setOpaque(false);
            setLayout(new BorderLayout());
            caption.setText(title);
            caption.setFont(Theme.font(Font.BOLD, 11f));
            caption.setForeground(Theme.MUTED);
            value.setFont(Theme.font(Font.BOLD, 30f));
            value.setForeground(Theme.TITLE);
            detail.setFont(Theme.font(Font.PLAIN, 12f));
            detail.setForeground(Theme.MUTED);
            JPanel box = new JPanel();
            box.setOpaque(false);
            box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
            box.setBorder(new EmptyBorder(12, 16, 8, 16));
            box.add(caption);
            box.add(Box.createVerticalStrut(2));
            box.add(value);
            box.add(Box.createVerticalStrut(2));
            box.add(detail);
            add(Ui.card(box));
        }

        void set(String big, String small) {
            value.setText(big);
            detail.setText(small);
        }
    }
}
