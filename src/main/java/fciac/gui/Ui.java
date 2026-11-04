package fciac.gui;

import fciac.model.Team;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.sql.SQLException;

/** Small building blocks shared by every screen: tables, cards, rows of controls. */
final class Ui {
    private Ui() {}

    @FunctionalInterface
    interface SqlRunnable { void run() throws SQLException; }

    /** Runs database work from a button or menu and shows a friendly message if it fails. */
    static void run(Component parent, SqlRunnable work) {
        try {
            work.run();
        } catch (SQLException | RuntimeException e) {
            error(parent, e);
        }
    }

    static void error(Component parent, Throwable e) {
        String msg = e.getMessage() == null ? e.toString() : e.getMessage();
        JOptionPane.showMessageDialog(parent, msg, "Something went wrong", JOptionPane.ERROR_MESSAGE);
    }

    static DefaultTableModel model(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }

            // Numbers sort as numbers, not as text.
            @Override public Class<?> getColumnClass(int c) {
                for (int r = 0; r < getRowCount(); r++) {
                    Object v = getValueAt(r, c);
                    if (v != null) return v.getClass();
                }
                return Object.class;
            }
        };
    }

    static JTable table(DefaultTableModel model) {
        JTable t = new JTable(model);
        t.setRowHeight(34);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
        t.setBackground(Theme.CARD);
        t.setAutoCreateRowSorter(true);
        t.setFocusable(false);
        t.setSelectionBackground(Theme.SELECT);
        t.setSelectionForeground(Theme.TEXT);
        t.setFont(Theme.font(Font.PLAIN, 14f));
        t.setDefaultRenderer(Object.class, new CellRenderer(SwingConstants.LEFT, false));

        JTableHeader header = t.getTableHeader();
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(0, 38));
        final TableCellRenderer base = header.getDefaultRenderer();
        header.setDefaultRenderer((tbl, value, sel, focus, row, col) -> {
            Component c = base.getTableCellRendererComponent(tbl,
                    value == null ? null : value.toString().toUpperCase(), sel, false, row, col);
            if (c instanceof JLabel l) {
                // line each heading up with the values underneath it
                int align = SwingConstants.LEFT;
                TableCellRenderer body = tbl.getColumnModel().getColumn(col).getCellRenderer();
                if (body instanceof CellRenderer cr) align = cr.align;
                l.setFont(Theme.font(Font.BOLD, 11f));
                l.setForeground(Theme.MUTED);
                l.setBackground(Theme.CARD);
                l.setOpaque(true);
                l.setHorizontalAlignment(align);
                l.setBorder(new CompoundBorder(new MatteBorder(0, 0, 1, 0, Theme.LINE),
                        new EmptyBorder(0, 12, 0, 12)));
            }
            return c;
        });
        return t;
    }

    /** Styles one column: alignment, and optionally a round team badge next to the text. */
    static void col(JTable t, int index, int align, boolean badge, int width) {
        TableColumn c = t.getColumnModel().getColumn(index);
        c.setCellRenderer(new CellRenderer(align, badge));
        c.setPreferredWidth(width);
    }

    static JComponent tableCard(JTable t) {
        JScrollPane sp = new JScrollPane(t);
        sp.setBorder(null);
        sp.getViewport().setBackground(Theme.CARD);
        return card(sp);
    }

    /** A white (or dark) rounded panel with a thin border and a soft shadow underneath. */
    static JPanel card(JComponent inner) {
        JPanel p = new RoundedPanel();
        p.setLayout(new BorderLayout());
        p.setBorder(new EmptyBorder(4, 4, 7, 4));
        p.add(inner, BorderLayout.CENTER);
        return p;
    }

    static final class RoundedPanel extends JPanel {
        RoundedPanel() { setOpaque(false); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth() - 1, h = getHeight() - 4;
            if (!Theme.dark) {                       // soft shadow, light mode only
                g2.setColor(new Color(20, 33, 61, 10));
                g2.fillRoundRect(1, 3, w - 1, h, 14, 14);
                g2.setColor(new Color(20, 33, 61, 12));
                g2.fillRoundRect(0, 2, w, h, 14, 14);
            }
            g2.setColor(Theme.CARD);
            g2.fillRoundRect(0, 0, w, h, 14, 14);
            g2.setColor(Theme.LINE);
            g2.drawRoundRect(0, 0, w, h, 14, 14);
            g2.dispose();
        }
    }

    static JPanel page() {
        JPanel p = new JPanel(new BorderLayout(0, 14));
        p.setBackground(Theme.BG);
        p.setBorder(new EmptyBorder(18, 28, 16, 28));
        return p;
    }

    /** A row of labels and inputs across the top of a screen, with an optional note under it. */
    static JComponent controls(String note, Component... parts) {
        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setOpaque(false);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (Component c : parts) row.add(c);
        box.add(row);
        if (note != null) {
            JLabel l = muted(note);
            l.setBorder(new EmptyBorder(8, 0, 0, 0));
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            box.add(l);
        }
        return box;
    }

    static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.BOLD, 13f));
        l.setForeground(Theme.TEXT);
        return l;
    }

    static JLabel muted(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.PLAIN, 12f));
        l.setForeground(Theme.MUTED);
        return l;
    }

    /** A drop-down or list row that shows the team's badge next to its name. */
    static ListCellRenderer<Object> teamRenderer() {
        return new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                    boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, false);
                if (value instanceof Team t) {
                    setText(t.name());
                    setIcon(Theme.badge(t.name(), 22));
                    setIconTextGap(10);
                }
                setBorder(new EmptyBorder(5, 10, 5, 10));
                setBackground(selected ? Theme.SELECT : Theme.CARD);
                setForeground(Theme.TEXT);
                return this;
            }
        };
    }

    /** Table cells: zebra stripes, padding, optional team badge, numbers formatted nicely. */
    static final class CellRenderer extends DefaultTableCellRenderer {
        final int align;
        private final boolean badge;

        CellRenderer(int align, boolean badge) {
            this.align = align;
            this.badge = badge;
        }

        @Override protected void setValue(Object value) {
            if (value instanceof Double d) setText(String.format("%.1f", d));
            else super.setValue(value);
        }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                                 boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, false, row, col);
            setBorder(new EmptyBorder(0, 12, 0, 12));
            setHorizontalAlignment(align);
            setForeground(Theme.TEXT);
            if (!sel) setBackground(row % 2 == 0 ? Theme.CARD : Theme.STRIPE);
            if (badge && v != null) {
                setIcon(Theme.badge(v.toString(), 22));
                setIconTextGap(10);
            } else {
                setIcon(null);
            }
            return this;
        }
    }

    /** A rating drawn as a horizontal bar. */
    static final class BarRenderer extends JComponent implements TableCellRenderer {
        private double fraction;
        private boolean selected;
        private int row;
        private double min = 1400, max = 1600;

        void range(double min, double max) {
            this.min = min;
            this.max = Math.max(max, min + 1);
        }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                                 boolean focus, int row, int col) {
            double value = v instanceof Number n ? n.doubleValue() : min;
            fraction = Math.max(0.04, Math.min(1.0, (value - min) / (max - min)));
            selected = sel;
            this.row = row;
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(selected ? Theme.SELECT : (row % 2 == 0 ? Theme.CARD : Theme.STRIPE));
            g2.fillRect(0, 0, getWidth(), getHeight());
            int pad = 12, h = 10, y = (getHeight() - h) / 2, w = getWidth() - pad * 2;
            g2.setColor(Theme.LINE);
            g2.fillRoundRect(pad, y, w, h, h, h);
            g2.setColor(Theme.ACCENT);
            g2.fillRoundRect(pad, y, (int) (w * fraction), h, h, h);
            g2.dispose();
        }
    }
}
