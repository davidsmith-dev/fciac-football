package fciac.gui;

import fciac.model.Team;
import fciac.service.RatingService;
import fciac.service.ScorePredictor;
import fciac.service.TeamRating;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pick two teams and see a predicted final score and win probability. */
final class MatchupPanel extends JPanel implements Reloadable {
    private final Services s;
    private final JComboBox<Team> home = new JComboBox<>();
    private final JComboBox<Team> away = new JComboBox<>();
    private final JButton swap = new JButton("Swap");
    private final JCheckBox fciacOnly = new JCheckBox("FCIAC teams only");

    private final TeamCard homeCard = new TeamCard("HOME");
    private final TeamCard awayCard = new TeamCard("AWAY");
    private final WinBar winBar = new WinBar();
    private final JLabel message = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel[][] stats = new JLabel[3][3];

    private Map<Integer, TeamRating> ratings = new HashMap<>();
    private Set<String> rosterTeams = Set.of();
    private boolean loading;

    MatchupPanel(Services s) {
        this.s = s;
        setLayout(new BorderLayout());
        JPanel page = Ui.page();

        home.setRenderer(Ui.teamRenderer());
        away.setRenderer(Ui.teamRenderer());
        home.setPrototypeDisplayValue(new Team(0, "Fairfield Ludlowe  ", "", null));
        away.setPrototypeDisplayValue(new Team(0, "Fairfield Ludlowe  ", "", null));
        fciacOnly.setOpaque(false);

        page.add(Ui.controls(null, Ui.label("Home"), home, Ui.label("Away"), away, swap, fciacOnly),
                BorderLayout.NORTH);

        JPanel scoreboard = new JPanel(new GridBagLayout());
        scoreboard.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
        g.gridx = 0; scoreboard.add(homeCard, g);
        JLabel vs = new JLabel("VS");
        vs.setFont(Theme.font(Font.BOLD, 20f));
        vs.setForeground(Theme.MUTED);
        g.gridx = 1; g.weightx = 0; g.insets = new Insets(0, 24, 0, 24); scoreboard.add(vs, g);
        g.gridx = 2; g.weightx = 1; g.insets = new Insets(0, 0, 0, 0); scoreboard.add(awayCard, g);

        JPanel statsGrid = new JPanel(new GridLayout(4, 3, 0, 8));
        statsGrid.setOpaque(false);
        statsGrid.setBorder(new EmptyBorder(8, 40, 0, 40));
        String[] names = {"Rating", "Points scored per game", "Points allowed per game"};
        statsGrid.add(new JLabel(""));
        statsGrid.add(new JLabel(""));
        statsGrid.add(new JLabel(""));
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                JLabel l = new JLabel(" ", c == 0 ? SwingConstants.LEFT : (c == 1 ? SwingConstants.CENTER : SwingConstants.RIGHT));
                l.setFont(Theme.font(c == 1 ? Font.PLAIN : Font.BOLD, c == 1 ? 12f : 17f));
                l.setForeground(c == 1 ? Theme.MUTED : Theme.TEXT);
                stats[r][c] = l;
                statsGrid.add(l);
            }
            stats[r][1].setText(names[r]);
        }
        // remove the three empty header cells so the grid is just the three data rows
        statsGrid.remove(0); statsGrid.remove(0); statsGrid.remove(0);
        ((GridLayout) statsGrid.getLayout()).setRows(3);

        message.setFont(Theme.font(Font.PLAIN, 15f));
        message.setForeground(Theme.MUTED);

        JLabel note = Ui.muted("<html><div style='text-align:center'>Predicted score = average of each team's scoring and "
                + "the other team's points allowed, plus a small home-field bump.<br>Win chance comes from the team ratings (including any manual boosts set on the Rankings tab).</div></html>");
        note.setHorizontalAlignment(SwingConstants.CENTER);

        JPanel inner = new JPanel();
        inner.setOpaque(false);
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        inner.setBorder(new EmptyBorder(28, 30, 24, 30));
        scoreboard.setAlignmentX(CENTER_ALIGNMENT);
        winBar.setAlignmentX(CENTER_ALIGNMENT);
        statsGrid.setAlignmentX(CENTER_ALIGNMENT);
        message.setAlignmentX(CENTER_ALIGNMENT);
        note.setAlignmentX(CENTER_ALIGNMENT);
        inner.add(scoreboard);
        inner.add(Box.createVerticalStrut(26));
        inner.add(winBar);
        inner.add(Box.createVerticalStrut(24));
        inner.add(statsGrid);
        inner.add(Box.createVerticalStrut(18));
        inner.add(message);
        inner.add(Box.createVerticalGlue());
        inner.add(note);

        JPanel card = Ui.card(inner);
        card.setBackground(Theme.CARD);
        inner.setBackground(Theme.CARD);
        inner.setOpaque(true);
        page.add(card, BorderLayout.CENTER);
        add(page);

        home.addActionListener(e -> { if (!loading) predict(); });
        away.addActionListener(e -> { if (!loading) predict(); });
        swap.addActionListener(e -> {
            Object h = home.getSelectedItem();
            loading = true;
            home.setSelectedItem(away.getSelectedItem());
            away.setSelectedItem(h);
            loading = false;
            predict();
        });
        fciacOnly.addActionListener(e -> Ui.run(this, () -> fillTeams(true)));
    }

    @Override public void reload() throws SQLException {
        rosterTeams = s.teams.namesWithRosters();
        boolean mixed = !rosterTeams.isEmpty() && rosterTeams.size() < s.teams.findAll().size();
        fciacOnly.setEnabled(!rosterTeams.isEmpty());
        fciacOnly.setSelected(mixed);
        fillTeams(true);
    }

    private void fillTeams(boolean reset) throws SQLException {
        List<TeamRating> ranked = s.ranked(true);
        ratings = new HashMap<>();
        for (TeamRating r : ranked) ratings.put(r.getTeamId(), r);

        Map<Integer, Team> byId = new HashMap<>();
        for (Team t : s.teams.findAll()) byId.put(t.id(), t);

        loading = true;
        try {
            home.removeAllItems();
            away.removeAllItems();
            // best-rated teams first, so the defaults are the two strongest
            for (TeamRating r : ranked) {
                Team t = byId.get(r.getTeamId());
                if (fciacOnly.isSelected() && !rosterTeams.contains(t.name())) continue;
                home.addItem(t);
                away.addItem(t);
            }
            if (home.getItemCount() > 1) away.setSelectedIndex(1);
        } finally {
            loading = false;
        }
        predict();
    }

    private void predict() {
        Team h = (Team) home.getSelectedItem();
        Team a = (Team) away.getSelectedItem();
        if (h == null || a == null) {
            show(null, null, null, null, "Add some teams and games first.");
            return;
        }
        if (h.id() == a.id()) {
            show(h, a, null, null, "Pick two different teams.");
            return;
        }
        try {
            double[] hAvg = s.games.averages(h.id());
            double[] aAvg = s.games.averages(a.id());
            if (hAvg == null || aAvg == null) {
                show(h, a, null, null, "One of these teams has no games on record yet.");
                return;
            }
            TeamRating hr = ratings.get(h.id());
            TeamRating ar = ratings.get(a.id());
            double p = RatingService.homeWinProbability(hr, ar);
            int[] score = ScorePredictor.predict(hAvg, aAvg, p);
            show(h, a, score, p, " ");
            stats[0][0].setText(String.format("%.0f", hr.getRating()));
            stats[0][2].setText(String.format("%.0f", ar.getRating()));
            stats[1][0].setText(String.format("%.1f", hAvg[0]));
            stats[1][2].setText(String.format("%.1f", aAvg[0]));
            stats[2][0].setText(String.format("%.1f", hAvg[1]));
            stats[2][2].setText(String.format("%.1f", aAvg[1]));
        } catch (SQLException e) {
            Ui.error(this, e);
        }
    }

    private void show(Team h, Team a, int[] score, Double probHome, String msg) {
        homeCard.set(h, score == null ? null : score[0]);
        awayCard.set(a, score == null ? null : score[1]);
        winBar.set(h, a, probHome);
        message.setText(msg);
        for (JLabel[] row : stats) { row[0].setText(" "); row[2].setText(" "); }
    }

    /** One team's badge, name, and predicted score. */
    private static final class TeamCard extends JPanel {
        private final JLabel badge = new JLabel();
        private final JLabel name = new JLabel(" ", SwingConstants.CENTER);
        private final JLabel score = new JLabel("–", SwingConstants.CENTER);

        TeamCard(String side) {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            JLabel tag = Ui.muted(side);
            tag.setFont(Theme.font(Font.BOLD, 11f));
            name.setFont(Theme.font(Font.BOLD, 20f));
            name.setForeground(Theme.TEXT);
            score.setFont(Theme.font(Font.BOLD, 76f));
            score.setForeground(Theme.TITLE);
            for (JComponent c : new JComponent[]{tag, badge, name, score}) c.setAlignmentX(CENTER_ALIGNMENT);
            add(tag);
            add(Box.createVerticalStrut(8));
            add(badge);
            add(Box.createVerticalStrut(8));
            add(name);
            add(score);
        }

        void set(Team t, Integer pts) {
            badge.setIcon(t == null ? null : Theme.badge(t.name(), 64));
            name.setText(t == null ? " " : t.name());
            score.setText(pts == null ? "–" : String.valueOf(pts));
        }
    }

    /** A bar split between the two teams' colors by win probability. */
    private static final class WinBar extends JComponent {
        private Team home, away;
        private Double prob;

        WinBar() {
            setPreferredSize(new Dimension(640, 62));
            setMaximumSize(new Dimension(900, 62));
        }

        void set(Team h, Team a, Double p) {
            home = h; away = a; prob = p;
            repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), barH = 20, y = 28;
            g2.setFont(Theme.font(Font.BOLD, 13f));
            FontMetrics fm = g2.getFontMetrics();
            if (prob == null || home == null || away == null) {
                g2.setColor(Theme.LINE);
                g2.fillRoundRect(0, y, w, barH, barH, barH);
                g2.setColor(Theme.MUTED);
                String t = "Win probability";
                g2.drawString(t, (w - fm.stringWidth(t)) / 2, 18);
                g2.dispose();
                return;
            }
            int split = (int) Math.round(w * prob);
            Shape clip = new java.awt.geom.RoundRectangle2D.Float(0, y, w, barH, barH, barH);
            g2.setClip(clip);
            g2.setColor(Theme.teamColor(home.name()));
            g2.fillRect(0, y, split, barH);
            g2.setColor(Theme.teamColor(away.name()));
            g2.fillRect(split, y, w - split, barH);
            g2.setClip(null);
            g2.setColor(Theme.CARD);
            g2.fillRect(Math.max(0, split - 1), y, 2, barH);

            g2.setColor(Theme.TEXT);
            String hp = Math.round(prob * 100) + "%";
            String ap = Math.round((1 - prob) * 100) + "%";
            g2.drawString(hp, 0, 18);
            g2.drawString(ap, w - fm.stringWidth(ap), 18);
            g2.setColor(Theme.MUTED);
            g2.setFont(Theme.font(Font.PLAIN, 12f));
            String mid = "chance to win";
            g2.drawString(mid, (w - g2.getFontMetrics().stringWidth(mid)) / 2, 18);
            g2.dispose();
        }
    }
}
