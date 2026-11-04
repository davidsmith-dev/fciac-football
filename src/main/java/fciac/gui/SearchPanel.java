package fciac.gui;

import fciac.model.Player;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.sql.SQLException;

/** Find a player by last name, optionally limited to one position. */
final class SearchPanel extends JPanel implements Reloadable {
    private final Services s;
    private final JTextField name = new JTextField(20);
    private final JComboBox<String> position = new JComboBox<>(
            new String[]{"Any position", "QB", "RB", "WR", "TE", "OL", "DL", "LB", "DB", "K", "P", "ATH"});
    private final JLabel result = Ui.muted(" ");
    private final DefaultTableModel model = Ui.model("#", "Player", "Pos", "Team", "Class of");

    SearchPanel(Services s) {
        this.s = s;
        setLayout(new BorderLayout());
        JPanel page = Ui.page();

        name.putClientProperty("JTextField.placeholderText", "Type a last name");
        name.setFont(Theme.font(java.awt.Font.PLAIN, 14f));

        JTable t = Ui.table(model);
        Ui.col(t, 0, SwingConstants.CENTER, false, 60);
        Ui.col(t, 1, SwingConstants.LEFT, false, 240);
        Ui.col(t, 2, SwingConstants.CENTER, false, 70);
        Ui.col(t, 3, SwingConstants.LEFT, true, 260);
        Ui.col(t, 4, SwingConstants.RIGHT, false, 100);

        page.add(Ui.controls(null, Ui.label("Last name"), name, Ui.label("Position"), position, result),
                BorderLayout.NORTH);
        page.add(Ui.tableCard(t), BorderLayout.CENTER);
        add(page);

        name.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { search(); }
            @Override public void removeUpdate(DocumentEvent e)  { search(); }
            @Override public void changedUpdate(DocumentEvent e) { search(); }
        });
        position.addActionListener(e -> search());
    }

    @Override public void reload() { search(); }

    private void search() {
        Ui.run(this, () -> {
            String pos = (String) position.getSelectedItem();
            boolean any = pos == null || pos.startsWith("Any");
            java.util.List<Player> found = s.players.search(name.getText().trim(), any ? null : pos);
            model.setRowCount(0);
            for (Player p : found) {
                model.addRow(new Object[]{p.jersey(), p.firstName() + " " + p.lastName(), p.position(),
                        p.teamName(), p.gradYear()});
            }
            result.setText(found.size() + (found.size() == 1 ? " player" : " players"));
        });
    }
}
