package fciac.gui;

import fciac.model.Player;
import fciac.model.Team;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Pick a team on the left, see its players on the right. */
final class RostersPanel extends JPanel implements Reloadable {
    private final Services s;
    private final Runnable onChange;
    private final JTable table;
    private List<Player> shownPlayers = new ArrayList<>();
    private final DefaultListModel<Team> teams = new DefaultListModel<>();
    private final JList<Team> teamList = new JList<>(teams);
    private final JComboBox<String> position = new JComboBox<>();
    private final JLabel heading = new JLabel(" ");
    private final JLabel count = Ui.muted(" ");
    private final DefaultTableModel model = Ui.model("#", "Player", "Pos", "Class of");
    private boolean loading;

    RostersPanel(Services s, Runnable onChange) {
        this.s = s;
        this.onChange = onChange;
        setLayout(new BorderLayout());
        JPanel page = Ui.page();

        teamList.setCellRenderer(Ui.teamRenderer());
        teamList.setFixedCellHeight(38);
        teamList.setSelectionBackground(Theme.SELECT);
        teamList.setBackground(Theme.CARD);
        JScrollPane listScroll = new JScrollPane(teamList);
        listScroll.setBorder(null);
        listScroll.setPreferredSize(new Dimension(250, 0));
        JComponent left = Ui.card(listScroll);

        heading.setFont(Theme.font(Font.BOLD, 20f));
        heading.setForeground(Theme.TEXT);
        JPanel titleBlock = new JPanel();
        titleBlock.setOpaque(false);
        titleBlock.setLayout(new BoxLayout(titleBlock, BoxLayout.Y_AXIS));
        titleBlock.add(heading);
        titleBlock.add(count);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(titleBlock, BorderLayout.WEST);
        JPanel filter = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        filter.setOpaque(false);
        filter.add(Ui.label("Position"));
        filter.add(position);
        JButton add = new JButton("Add player");
        JButton edit = new JButton("Edit");
        JButton delete = new JButton("Delete");
        filter.add(Box.createHorizontalStrut(10));
        filter.add(add);
        filter.add(edit);
        filter.add(delete);
        add.addActionListener(e -> Ui.run(this, this::addPlayer));
        edit.addActionListener(e -> Ui.run(this, this::editPlayer));
        delete.addActionListener(e -> Ui.run(this, this::deletePlayer));
        top.add(filter, BorderLayout.EAST);
        top.setBorder(new EmptyBorder(0, 0, 12, 0));

        JTable t = Ui.table(model);
        table = t;
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) Ui.run(RostersPanel.this, RostersPanel.this::editPlayer);
            }
        });
        Ui.col(t, 0, SwingConstants.CENTER, false, 60);
        Ui.col(t, 1, SwingConstants.LEFT, false, 280);
        Ui.col(t, 2, SwingConstants.CENTER, false, 70);
        Ui.col(t, 3, SwingConstants.RIGHT, false, 100);

        JPanel right = new JPanel(new BorderLayout());
        right.setOpaque(false);
        right.add(top, BorderLayout.NORTH);
        right.add(Ui.tableCard(t), BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(18, 0));
        body.setOpaque(false);
        body.add(left, BorderLayout.WEST);
        body.add(right, BorderLayout.CENTER);
        page.add(body, BorderLayout.CENTER);
        add(page);

        teamList.addListSelectionListener(e -> { if (!e.getValueIsAdjusting() && !loading) Ui.run(this, this::fill); });
        position.addActionListener(e -> { if (!loading) Ui.run(this, this::fill); });
    }

    @Override public void reload() throws SQLException {
        loading = true;
        try {
            Team keep = teamList.getSelectedValue();
            Set<String> withRosters = s.teams.namesWithRosters();
            teams.clear();
            for (Team t : s.teams.findAll()) if (withRosters.contains(t.name())) teams.addElement(t);

            List<String> positions = new ArrayList<>(List.of("All", "QB", "RB", "WR", "TE", "OL", "DL", "LB", "DB", "K", "P", "ATH"));
            position.setModel(new DefaultComboBoxModel<>(positions.toArray(new String[0])));

            if (!teams.isEmpty()) {
                int idx = 0;
                for (int i = 0; i < teams.size() && keep != null; i++) {
                    if (teams.get(i).id() == keep.id()) idx = i;
                }
                teamList.setSelectedIndex(idx);
            }
        } finally {
            loading = false;
        }
        fill();
    }

    private void fill() throws SQLException {
        model.setRowCount(0);
        shownPlayers = new ArrayList<>();
        Team t = teamList.getSelectedValue();
        if (t == null) {
            heading.setText("No rosters yet");
            count.setText("Import a players CSV from the File menu.");
            return;
        }
        String pos = (String) position.getSelectedItem();
        List<Player> roster = s.players.findByTeam(t.id());
        int shown = 0;
        for (Player p : roster) {
            if (pos != null && !pos.equals("All") && !pos.equals(p.position())) continue;
            model.addRow(new Object[]{p.jersey(), p.firstName() + " " + p.lastName(), p.position(), p.gradYear()});
            shownPlayers.add(p);
            shown++;
        }
        heading.setText(t.name());
        count.setText(shown + (shown == 1 ? " player" : " players")
                + (shown != roster.size() ? " shown of " + roster.size() : ""));
    }

    // ---------- editing ----------

    private Set<Integer> jerseysTaken(Team t, Player except) throws SQLException {
        Set<Integer> taken = new java.util.HashSet<>();
        for (Player p : s.players.findByTeam(t.id())) {
            if (except == null || p.id() != except.id()) taken.add(p.jersey());
        }
        return taken;
    }

    private void addPlayer() throws SQLException {
        Team t = teamList.getSelectedValue();
        if (t == null) return;
        Player p = PlayerDialog.show(this, t, null, jerseysTaken(t, null));
        if (p == null) return;
        s.players.insert(p);
        onChange.run();
    }

    private Player selectedPlayer() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Click a player in the table first.", "Pick a player",
                    JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return shownPlayers.get(table.convertRowIndexToModel(row));
    }

    private void editPlayer() throws SQLException {
        Team t = teamList.getSelectedValue();
        Player old = selectedPlayer();
        if (t == null || old == null) return;
        Player p = PlayerDialog.show(this, t, old, jerseysTaken(t, old));
        if (p == null) return;
        s.players.updateAll(p);
        onChange.run();
    }

    private void deletePlayer() throws SQLException {
        Player p = selectedPlayer();
        if (p == null) return;
        int ok = JOptionPane.showConfirmDialog(this,
                "Delete " + p.firstName() + " " + p.lastName() + " from " + p.teamName() + "?\nThis cannot be undone.",
                "Delete player", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        s.players.delete(p.id());
        onChange.run();
    }
}
