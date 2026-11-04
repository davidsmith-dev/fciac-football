package fciac.gui;

import fciac.model.Team;
import fciac.service.RatingService;
import fciac.service.TeamRating;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.sql.SQLException;
import java.util.*;
import java.util.List;

/** Power rating week by week for any teams you pick, drawn as a line chart. */
final class TrendsPanel extends JPanel implements Reloadable {
    private static final int MAX_LINES = 8;
    private static final Color[] LINE_COLORS = {
            new Color(0x4C78A8), new Color(0xF58518), new Color(0x54A24B), new Color(0xE45756),
            new Color(0xB279A2), new Color(0x9D755D), new Color(0x2CB5B0), new Color(0xE0B000)};

    private final Services s;
    private final DefaultListModel<Team> teams = new DefaultListModel<>();
    private final JList<Team> list = new JList<>(teams);
    private final JCheckBox withBoosts = new JCheckBox("Include power boosts", true);
    private final Chart chart = new Chart();
    private final JLabel note = Ui.muted(" ");
    private RatingService.History history;
    private boolean loading;

    TrendsPanel(Services s) {
        this.s = s;
        setLayout(new BorderLayout());
        JPanel page = Ui.page();

        list.setCellRenderer(Ui.teamRenderer());
        list.setFixedCellHeight(36);
        list.setBackground(Theme.CARD);
        list.setSelectionBackground(Theme.SELECT);
        list.setSelectionForeground(Theme.TEXT);
        list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Theme.CARD);

        JButton top5 = new JButton("Top 5");
        JButton clear = new JButton("Clear");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        buttons.setBackground(Theme.CARD);
        buttons.add(top5);
        buttons.add(clear);
        JPanel leftInner = new JPanel(new BorderLayout());
        leftInner.setBackground(Theme.CARD);
        leftInner.add(scroll, BorderLayout.CENTER);
        leftInner.add(buttons, BorderLayout.SOUTH);
        JComponent left = Ui.card(leftInner);
        left.setPreferredSize(new Dimension(250, 0));

        JPanel right = new JPanel(new BorderLayout());
        right.setOpaque(false);
        right.add(Ui.card(chart), BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(18, 0));
        body.setOpaque(false);
        body.add(left, BorderLayout.WEST);
        body.add(right, BorderLayout.CENTER);

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(Ui.controls("Pick teams on the left (hold Cmd or Ctrl to pick several). Move the mouse over the "
                + "chart to read each team's rating that week.", withBoosts), BorderLayout.CENTER);
        note.setBorder(new EmptyBorder(4, 0, 0, 0));
        header.add(note, BorderLayout.SOUTH);

        page.add(header, BorderLayout.NORTH);
        page.add(body, BorderLayout.CENTER);
        add(page);

        withBoosts.setOpaque(false);
        withBoosts.addActionListener(e -> Ui.run(this, this::recompute));
        list.addListSelectionListener(e -> { if (!e.getValueIsAdjusting() && !loading) updateChart(); });
        top5.addActionListener(e -> Ui.run(this, () -> selectTop(5)));
        clear.addActionListener(e -> list.clearSelection());
    }

    @Override public void reload() throws SQLException {
        Set<Integer> keep = new HashSet<>();
        for (Team t : list.getSelectedValuesList()) keep.add(t.id());

        Set<String> withRosters = s.teams.namesWithRosters();
        Map<Integer, Team> byId = new HashMap<>();
        for (Team t : s.teams.findAll()) byId.put(t.id(), t);

        loading = true;
        try {
            teams.clear();
            for (TeamRating r : s.ranked(true)) {      // list is ordered by current strength
                Team t = byId.get(r.getTeamId());
                if (withRosters.isEmpty() || withRosters.contains(t.name())) teams.addElement(t);
            }
            if (keep.isEmpty()) {
                selectTop(4);
            } else {
                List<Integer> idx = new ArrayList<>();
                for (int i = 0; i < teams.size(); i++) if (keep.contains(teams.get(i).id())) idx.add(i);
                list.setSelectedIndices(idx.stream().mapToInt(Integer::intValue).toArray());
            }
        } finally {
            loading = false;
        }
        recompute();
    }

    private void selectTop(int n) {
        int count = Math.min(n, teams.size());
        if (count == 0) { list.clearSelection(); return; }
        int[] idx = new int[count];
        for (int i = 0; i < count; i++) idx[i] = i;
        list.setSelectedIndices(idx);
    }

    private void recompute() throws SQLException {
        Map<Integer, Integer> boosts = withBoosts.isSelected() ? s.adjustments.all() : Map.of();
        history = s.ratings.history(s.teams.findAll(), s.games.findAllChronological(), boosts);
        updateChart();
    }

    private void updateChart() {
        if (history == null) return;
        List<Line> lines = new ArrayList<>();
        List<Team> picked = list.getSelectedValuesList();
        for (Team t : picked) {
            if (lines.size() == MAX_LINES) break;
            double[] v = history.series().get(t.id());
            if (v != null) lines.add(new Line(t.name(), LINE_COLORS[lines.size()], v));
        }
        note.setText(picked.size() > MAX_LINES ? "Showing the first " + MAX_LINES + " teams you picked." : " ");
        chart.show(history.labels(), lines);
    }

    private record Line(String name, Color color, double[] values) {}

    /** The chart itself, painted by hand. */
    private static final class Chart extends JComponent {
        private List<String> labels = List.of();
        private List<Line> lines = List.of();
        private int hover = -1;

        Chart() {
            setOpaque(true);
            addMouseMotionListener(new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) { pointer(e.getX()); }
            });
            addMouseListener(new MouseAdapter() {
                @Override public void mouseExited(MouseEvent e) { hover = -1; repaint(); }
            });
        }

        void show(List<String> labels, List<Line> lines) {
            this.labels = labels;
            this.lines = lines;
            hover = -1;
            repaint();
        }

        private int left() { return 58; }
        private int right() { return getWidth() - 28; }

        private double xAt(int i) {
            int n = Math.max(1, labels.size() - 1);
            return left() + (right() - left()) * (i / (double) n);
        }

        private void pointer(int x) {
            if (labels.size() < 2) return;
            int best = 0;
            for (int i = 1; i < labels.size(); i++) {
                if (Math.abs(xAt(i) - x) < Math.abs(xAt(best) - x)) best = i;
            }
            if (best != hover) { hover = best; repaint(); }
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(Theme.CARD);
            g2.fillRect(0, 0, getWidth(), getHeight());

            if (lines.isEmpty() || labels.size() < 2) {
                g2.setColor(Theme.MUTED);
                g2.setFont(Theme.font(Font.PLAIN, 15f));
                String t = labels.size() < 2 ? "No games to chart yet." : "Pick one or more teams on the left.";
                g2.drawString(t, (getWidth() - g2.getFontMetrics().stringWidth(t)) / 2, getHeight() / 2);
                g2.dispose();
                return;
            }

            int legendBottom = paintLegend(g2);
            int top = legendBottom + 14, bottom = getHeight() - 34;

            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            for (Line l : lines) for (double v : l.values()) { lo = Math.min(lo, v); hi = Math.max(hi, v); }
            double step = niceStep((hi - lo + 20) / 6);
            double yMin = Math.floor((lo - 10) / step) * step, yMax = Math.ceil((hi + 10) / step) * step;

            g2.setFont(Theme.font(Font.PLAIN, 11f));
            FontMetrics fm = g2.getFontMetrics();
            for (double v = yMin; v <= yMax + 0.001; v += step) {
                int y = (int) yOf(v, yMin, yMax, top, bottom);
                g2.setColor(Theme.LINE);
                g2.drawLine(left(), y, right(), y);
                g2.setColor(Theme.MUTED);
                String t = String.valueOf((int) Math.round(v));
                g2.drawString(t, left() - 10 - fm.stringWidth(t), y + fm.getAscent() / 2 - 1);
            }
            int every = Math.max(1, (int) Math.ceil(labels.size() / 12.0));
            for (int i = 0; i < labels.size(); i++) {
                if (i % every != 0 && i != labels.size() - 1) continue;
                String t = labels.get(i);
                g2.setColor(Theme.MUTED);
                g2.drawString(t, (int) xAt(i) - fm.stringWidth(t) / 2, bottom + 20);
            }

            if (hover >= 0) {
                g2.setColor(Theme.MUTED);
                g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
                g2.drawLine((int) xAt(hover), top, (int) xAt(hover), bottom);
            }

            g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (Line l : lines) {
                Path2D path = new Path2D.Double();
                for (int i = 0; i < l.values().length; i++) {
                    double x = xAt(i), y = yOf(l.values()[i], yMin, yMax, top, bottom);
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                g2.setColor(l.color());
                g2.draw(path);
                int last = l.values().length - 1;
                g2.fillOval((int) xAt(last) - 4, (int) yOf(l.values()[last], yMin, yMax, top, bottom) - 4, 8, 8);
                if (hover >= 0 && hover < l.values().length) {
                    int hx = (int) xAt(hover), hy = (int) yOf(l.values()[hover], yMin, yMax, top, bottom);
                    g2.setColor(Theme.CARD);
                    g2.fillOval(hx - 6, hy - 6, 12, 12);
                    g2.setColor(l.color());
                    g2.setStroke(new BasicStroke(2.4f));
                    g2.drawOval(hx - 5, hy - 5, 10, 10);
                    g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                }
            }
            if (hover >= 0) paintTooltip(g2, top);
            g2.dispose();
        }

        private static double yOf(double v, double yMin, double yMax, int top, int bottom) {
            return bottom - (v - yMin) / (yMax - yMin) * (bottom - top);
        }

        private static double niceStep(double raw) {
            for (double s : new double[]{5, 10, 20, 25, 50, 100, 200}) if (s >= raw) return s;
            return 500;
        }

        /** Color dot + team name + current rating, wrapping onto more rows if needed. Returns the bottom y. */
        private int paintLegend(Graphics2D g2) {
            g2.setFont(Theme.font(Font.BOLD, 12f));
            FontMetrics fm = g2.getFontMetrics();
            int x = left(), y = 22;
            List<Line> sorted = new ArrayList<>(lines);
            sorted.sort((a, b) -> Double.compare(b.values()[b.values().length - 1], a.values()[a.values().length - 1]));
            for (Line l : sorted) {
                String text = l.name() + "  " + Math.round(l.values()[l.values().length - 1]);
                int w = fm.stringWidth(text) + 30;
                if (x + w > right() && x > left()) { x = left(); y += 22; }
                g2.setColor(l.color());
                g2.fillRoundRect(x, y - 10, 12, 12, 4, 4);
                g2.setColor(Theme.TEXT);
                g2.drawString(text, x + 18, y);
                x += w;
            }
            return y;
        }

        private void paintTooltip(Graphics2D g2, int top) {
            List<Line> sorted = new ArrayList<>(lines);
            sorted.sort((a, b) -> Double.compare(value(b), value(a)));
            g2.setFont(Theme.font(Font.PLAIN, 12f));
            FontMetrics fm = g2.getFontMetrics();
            int rowH = 18, pad = 10;
            int w = fm.stringWidth(labels.get(hover));
            for (Line l : sorted) w = Math.max(w, fm.stringWidth(l.name() + "  " + Math.round(value(l))) + 18);
            w += pad * 2;
            int h = rowH * (sorted.size() + 1) + pad;
            int x = (int) xAt(hover) + 14;
            if (x + w > getWidth() - 6) x = (int) xAt(hover) - 14 - w;
            int y = top + 6;
            g2.setColor(Theme.dark ? new Color(0x25304A) : new Color(0x1B2130));
            g2.fillRoundRect(x, y, w, h, 10, 10);
            g2.setColor(new Color(0xB8C0D4));
            g2.drawString(labels.get(hover), x + pad, y + pad + 4);
            int row = 1;
            for (Line l : sorted) {
                int ry = y + pad + 4 + row * rowH;
                g2.setColor(l.color());
                g2.fillOval(x + pad, ry - 9, 9, 9);
                g2.setColor(Color.WHITE);
                g2.drawString(l.name() + "  " + Math.round(value(l)), x + pad + 15, ry);
                row++;
            }
        }

        private double value(Line l) {
            return l.values()[Math.min(hover, l.values().length - 1)];
        }
    }
}
