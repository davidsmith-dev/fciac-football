package fciac.gui;

import fciac.model.Player;
import fciac.model.Team;

import javax.swing.*;
import java.awt.*;
import java.util.Set;

/** The pop-up form for adding or editing one player. */
final class PlayerDialog {
    static final String[] POSITIONS = {"QB", "RB", "WR", "TE", "OL", "DL", "LB", "DB", "K", "P", "ATH"};

    private PlayerDialog() {}

    /**
     * Shows the form and returns the player the user typed (id/team filled in), or null if they cancelled.
     * existing is null when adding. takenJerseys are numbers already used by OTHER players on the team.
     */
    static Player show(Component parent, Team team, Player existing, Set<Integer> takenJerseys) {
        JTextField first = new JTextField(existing == null ? "" : existing.firstName(), 18);
        JTextField last = new JTextField(existing == null ? "" : existing.lastName(), 18);
        int startJersey = existing != null ? existing.jersey() : firstFree(takenJerseys);
        JSpinner jersey = new JSpinner(new SpinnerNumberModel(startJersey, 0, 99, 1));
        JComboBox<String> position = new JComboBox<>(POSITIONS);
        position.setSelectedItem(existing == null ? "ATH" : existing.position());
        Integer[] years = {2026, 2027, 2028, 2029, 2030};
        JComboBox<Integer> grad = new JComboBox<>(years);
        grad.setSelectedItem(existing == null ? Integer.valueOf(2027) : Integer.valueOf(existing.gradYear()));

        JPanel form = new JPanel(new GridLayout(0, 2, 12, 8));
        form.setOpaque(false);
        form.add(Ui.label("First name"));  form.add(first);
        form.add(Ui.label("Last name"));   form.add(last);
        form.add(Ui.label("Jersey #"));    form.add(jersey);
        form.add(Ui.label("Position"));    form.add(position);
        form.add(Ui.label("Class of"));    form.add(grad);

        String title = (existing == null ? "Add player to " : "Edit player on ") + team.name();
        while (true) {
            int ok = JOptionPane.showConfirmDialog(parent, form, title,
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (ok != JOptionPane.OK_OPTION) return null;

            String f = first.getText().trim(), l = last.getText().trim();
            int number = (Integer) jersey.getValue();
            String problem = null;
            if (f.isEmpty() || l.isEmpty()) problem = "Please enter a first and last name.";
            else if (takenJerseys.contains(number)) problem = "Jersey #" + number + " is already taken on " + team.name() + ".";
            if (problem != null) {
                JOptionPane.showMessageDialog(parent, problem, "Check the form", JOptionPane.WARNING_MESSAGE);
                continue;   // the form keeps what was typed
            }
            return new Player(existing == null ? 0 : existing.id(), team.id(), f, l, number,
                    (String) position.getSelectedItem(), (Integer) grad.getSelectedItem(), team.name());
        }
    }

    private static int firstFree(Set<Integer> taken) {
        for (int n = 0; n <= 99; n++) if (!taken.contains(n)) return n;
        return 0;
    }
}
