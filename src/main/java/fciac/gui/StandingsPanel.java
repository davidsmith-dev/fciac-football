package fciac.gui;

import fciac.model.StandingRow;
import fciac.service.TeamRating;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Win-loss records for a season. */
final class StandingsPanel extends JPanel implements Reloadable {
    private final Services s;
    private final JComboBox<Integer> season = new JComboBox<>();
    private final JCheckBox fciacOnly = new JCheckBox("FCIAC teams only");
    private final DefaultTableModel model = Ui.model("#", "Team", "W", "L", "PF", "PA", "Diff", "Power");
    private Set<String> rosterTeams = new HashSet<>();
    private boolean loading;

    StandingsPanel(Services s) {
        this.s = s;
        setLayout(new java.awt.BorderLayout());
        JPanel page = Ui.page();
        JTable t = Ui.table(model);
        Ui.col(t, 0, SwingConstants.CENTER, false, 50);
        Ui.col(t, 1, SwingConstants.LEFT, true, 300);
        for (int i = 2; i <= 6; i++) Ui.col(t, i, SwingConstants.RIGHT, false, 80);
        Ui.col(t, 7, SwingConstants.CENTER, false, 90);

        page.add(Ui.controls("Records are real results and include out-of-conference games. Power is the team's rank in the Rankings tab, boosts included. Click a heading to sort.",
                Ui.label("Season"), season, fciacOnly), java.awt.BorderLayout.NORTH);
        page.add(Ui.tableCard(t), java.awt.BorderLayout.CENTER);
        add(page);

        season.addActionListener(e -> { if (!loading) Ui.run(this, this::fill); });
        fciacOnly.addActionListener(e -> Ui.run(this, this::fill));
        fciacOnly.setOpaque(false);
    }

    @Override public void reload() throws SQLException {
        loading = true;
        try {
            Object keep = season.getSelectedItem();
            season.removeAllItems();
            for (int y : s.games.seasons()) season.addItem(y);
            if (keep != null) season.setSelectedItem(keep);
            rosterTeams = s.teams.namesWithRosters();
            boolean mixed = !rosterTeams.isEmpty() && rosterTeams.size() < s.teams.findAll().size();
            fciacOnly.setEnabled(!rosterTeams.isEmpty());
            fciacOnly.setSelected(mixed);
        } finally {
            loading = false;
        }
        fill();
    }

    private void fill() throws SQLException {
        model.setRowCount(0);
        Integer y = (Integer) season.getSelectedItem();
        if (y == null) return;
        // Power = the team's place on the Rankings tab (same group of teams as this table)
        Map<String, Integer> power = new HashMap<>();
        int place = 1;
        for (TeamRating tr : s.ranked(true)) {
            if (fciacOnly.isSelected() && !rosterTeams.contains(tr.getName())) continue;
            power.put(tr.getName(), place++);
        }
        int rank = 1;
        for (StandingRow r : s.games.standings(y)) {
            if (fciacOnly.isSelected() && !rosterTeams.contains(r.team())) continue;
            model.addRow(new Object[]{rank++, r.team(), r.wins(), r.losses(),
                    r.pointsFor(), r.pointsAgainst(), r.pointsFor() - r.pointsAgainst(), power.get(r.team())});
        }
    }
}
