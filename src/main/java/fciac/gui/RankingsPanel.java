package fciac.gui;

import fciac.model.Team;
import fciac.service.TeamRating;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Teams ordered by the Elo-style rating computed from every game, plus any manual boost. */
final class RankingsPanel extends JPanel implements Reloadable {
    private final Services s;
    private final Runnable onChange;
    private final JCheckBox fciacOnly = new JCheckBox("FCIAC teams only");
    private final JCheckBox withBoosts = new JCheckBox("Include power boosts", true);
    private final JButton adjust = new JButton("Adjust power…");
    private final JTable table;
    private final DefaultTableModel model = Ui.model("#", "Team", "Rating", "Boost", "Strength");
    private final Ui.BarRenderer bar = new Ui.BarRenderer();
    private Set<String> rosterTeams = new HashSet<>();

    RankingsPanel(Services s, Runnable onChange) {
        this.s = s;
        this.onChange = onChange;
        setLayout(new BorderLayout());
        JPanel page = Ui.page();
        table = Ui.table(model);
        Ui.col(table, 0, SwingConstants.CENTER, false, 50);
        Ui.col(table, 1, SwingConstants.LEFT, true, 300);
        Ui.col(table, 2, SwingConstants.RIGHT, false, 100);
        Ui.col(table, 3, SwingConstants.RIGHT, false, 80);
        table.getColumnModel().getColumn(4).setCellRenderer(bar);
        table.getColumnModel().getColumn(4).setPreferredWidth(280);
        table.setAutoCreateRowSorter(false);   // the strength column has no natural sort

        page.add(Ui.controls("Ratings start at 1500 and move after every game (result, margin, home field). "
                        + "A boost is a manual adjustment added on top.",
                        fciacOnly, withBoosts, adjust),
                BorderLayout.NORTH);
        page.add(Ui.tableCard(table), BorderLayout.CENTER);
        add(page);

        fciacOnly.setOpaque(false);
        withBoosts.setOpaque(false);
        fciacOnly.addActionListener(e -> Ui.run(this, this::fill));
        withBoosts.addActionListener(e -> Ui.run(this, this::fill));
        adjust.addActionListener(e -> Ui.run(this, this::adjustPower));
    }

    @Override public void reload() throws SQLException {
        rosterTeams = s.teams.namesWithRosters();
        boolean mixed = !rosterTeams.isEmpty() && rosterTeams.size() < s.teams.findAll().size();
        fciacOnly.setEnabled(!rosterTeams.isEmpty());
        fciacOnly.setSelected(mixed);
        fill();
    }

    private void fill() throws SQLException {
        model.setRowCount(0);
        Map<Integer, Integer> boosts = s.adjustments.all();
        List<TeamRating> ranked = s.ranked(withBoosts.isSelected());
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        int rank = 1;
        for (TeamRating r : ranked) {
            if (fciacOnly.isSelected() && !rosterTeams.contains(r.getName())) continue;
            min = Math.min(min, r.getRating());
            max = Math.max(max, r.getRating());
            int boost = withBoosts.isSelected() ? boosts.getOrDefault(r.getTeamId(), 0) : 0;
            model.addRow(new Object[]{rank++, r.getName(), r.getRating(),
                    boost == 0 ? "" : (boost > 0 ? "+" : "") + boost, r.getRating()});
        }
        if (model.getRowCount() > 0) bar.range(min - 15, max);
    }

    /** Pick a team and type a boost (or a penalty) in rating points. */
    private void adjustPower() throws SQLException {
        List<Team> all = s.teams.findAll();
        JComboBox<Team> pick = new JComboBox<>(all.toArray(new Team[0]));
        pick.setRenderer(Ui.teamRenderer());
        int row = table.getSelectedRow();
        if (row >= 0) {
            String name = (String) model.getValueAt(row, 1);
            for (Team t : all) if (t.name().equals(name)) pick.setSelectedItem(t);
        }
        Map<Integer, Integer> boosts = s.adjustments.all();
        JSpinner points = new JSpinner(new SpinnerNumberModel(
                boosts.getOrDefault(((Team) pick.getSelectedItem()).id(), 0).intValue(), -500, 500, 10));
        pick.addActionListener(e ->
                points.setValue(boosts.getOrDefault(((Team) pick.getSelectedItem()).id(), 0)));

        JPanel form = new JPanel(new java.awt.GridLayout(0, 1, 0, 6));
        form.setOpaque(false);
        form.add(Ui.label("Team"));
        form.add(pick);
        form.add(Ui.label("Boost in rating points (negative lowers it)"));
        form.add(points);
        form.add(Ui.muted("About 100 points is a big edge: it makes a team a 64% favorite over an equal one."));

        int ok = JOptionPane.showConfirmDialog(this, form, "Adjust team power",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        s.adjustments.set(((Team) pick.getSelectedItem()).id(), (Integer) points.getValue());
        onChange.run();
    }
}
