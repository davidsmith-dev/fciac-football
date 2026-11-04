package fciac.gui;

import fciac.model.LeaderRow;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.List;

/** Top players for a stat, using per-game stat rows. */
final class LeadersPanel extends JPanel implements Reloadable {
    private static final String[] LABELS = {"Rushing yards", "Passing yards", "Receiving yards", "Touchdowns", "Tackles"};
    private static final String[] KEYS = {"rush", "pass", "rec", "td", "tackles"};

    private final Services s;
    private final JComboBox<String> stat = new JComboBox<>(LABELS);
    private final JSpinner minGames = new JSpinner(new SpinnerNumberModel(1, 1, 20, 1));
    private final DefaultTableModel model = Ui.model("#", "Player", "Team", "Games", "Total");
    private final CardLayout cards = new CardLayout();
    private final JPanel stack = new JPanel(cards);

    LeadersPanel(Services s) {
        this.s = s;
        setLayout(new BorderLayout());
        JPanel page = Ui.page();

        JTable t = Ui.table(model);
        Ui.col(t, 0, SwingConstants.CENTER, false, 50);
        Ui.col(t, 1, SwingConstants.LEFT, false, 240);
        Ui.col(t, 2, SwingConstants.LEFT, true, 260);
        Ui.col(t, 3, SwingConstants.RIGHT, false, 80);
        Ui.col(t, 4, SwingConstants.RIGHT, false, 100);

        JLabel empty = new JLabel("No players match these settings.", SwingConstants.CENTER);
        empty.setFont(Theme.font(Font.PLAIN, 15f));
        empty.setForeground(Theme.MUTED);

        stack.setOpaque(false);
        stack.add(Ui.tableCard(t), "table");
        stack.add(Ui.card(empty), "empty");

        page.add(Ui.controls(null, Ui.label("Stat"), stat, Ui.label("Minimum games"), minGames), BorderLayout.NORTH);
        page.add(stack, BorderLayout.CENTER);
        add(page);

        stat.addActionListener(e -> Ui.run(this, this::fill));
        minGames.addChangeListener(e -> Ui.run(this, this::fill));
    }

    @Override public void reload() throws SQLException { fill(); }

    private void fill() throws SQLException {
        model.setRowCount(0);
        int i = Math.max(0, stat.getSelectedIndex());
        List<LeaderRow> rows = s.stats.leaderboard(KEYS[i], (Integer) minGames.getValue());
        int rank = 1;
        for (LeaderRow r : rows) model.addRow(new Object[]{rank++, r.player(), r.team(), r.games(), r.total()});
        cards.show(stack, rows.isEmpty() ? "empty" : "table");
    }
}
