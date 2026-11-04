package fciac.gui;

import fciac.model.Game;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.sql.SQLException;
import java.util.regex.Pattern;

/** Every game result in a season, with a quick team filter. */
final class GamesPanel extends JPanel implements Reloadable {
    private final Services s;
    private final JComboBox<Integer> season = new JComboBox<>();
    private final JTextField filter = new JTextField(18);
    private final DefaultTableModel model = Ui.model("Week", "Away", "Pts", "Home", "Pts");
    private final JTable table = Ui.table(model);
    private boolean loading;

    GamesPanel(Services s) {
        this.s = s;
        setLayout(new BorderLayout());
        JPanel page = Ui.page();

        Ui.col(table, 0, SwingConstants.CENTER, false, 70);
        Ui.col(table, 1, SwingConstants.LEFT, true, 260);
        Ui.col(table, 2, SwingConstants.RIGHT, false, 70);
        Ui.col(table, 3, SwingConstants.LEFT, true, 260);
        Ui.col(table, 4, SwingConstants.RIGHT, false, 70);

        filter.putClientProperty("JTextField.placeholderText", "Filter by team");
        page.add(Ui.controls(null, Ui.label("Season"), season, Ui.label("Team"), filter), BorderLayout.NORTH);
        page.add(Ui.tableCard(table), BorderLayout.CENTER);
        add(page);

        season.addActionListener(e -> { if (!loading) Ui.run(this, this::fill); });
        filter.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e)  { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
    }

    @Override public void reload() throws SQLException {
        loading = true;
        try {
            Object keep = season.getSelectedItem();
            season.removeAllItems();
            for (int y : s.games.seasons()) season.addItem(y);
            if (keep != null) season.setSelectedItem(keep);
        } finally {
            loading = false;
        }
        fill();
    }

    private void fill() throws SQLException {
        model.setRowCount(0);
        Integer y = (Integer) season.getSelectedItem();
        if (y == null) return;
        for (Game g : s.games.findBySeason(y)) {
            model.addRow(new Object[]{g.week(), g.awayName(), g.awayScore(), g.homeName(), g.homeScore()});
        }
        applyFilter();
    }

    @SuppressWarnings("unchecked")
    private void applyFilter() {
        TableRowSorter<DefaultTableModel> sorter = (TableRowSorter<DefaultTableModel>) table.getRowSorter();
        String text = filter.getText().trim();
        sorter.setRowFilter(text.isEmpty() ? null
                : RowFilter.regexFilter("(?i)" + Pattern.quote(text), 1, 3));
    }
}
