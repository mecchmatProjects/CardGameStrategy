package cardgames.ui.gui;

import cardgames.analytics.CrossFamilyAnalysisController;
import cardgames.analytics.CrossFamilyAnalysisController.ComparativeReport;
import cardgames.core.domain.GameMetrics;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;
import java.util.Locale;

/**
 * Visual Cross-Family Analytics dashboard combining a JTable and a Graphics2D
 * grouped bar chart comparing Solitaire, Poker, and Preferans.
 */
public class AnalyticsGuiPanel extends JPanel {

    private final CrossFamilyAnalysisController controller;
    private final DefaultTableModel tableModel;
    private final BarChartCanvas chartCanvas;
    private final JLabel statusLabel = new JLabel("Click Run Simulation to compute cross-family metrics.");
    private final JButton runButton = new JButton("Run Simulation");
    private final JSpinner trialsSpinner = new JSpinner(new SpinnerNumberModel(200, 20, 1000, 50));

    private ComparativeReport latestReport;

    public AnalyticsGuiPanel(CrossFamilyAnalysisController controller) {
        super(new BorderLayout());
        this.controller = controller;

        String[] columns = {
                "Card Game Family", "Branching", "Info Visibility",
                "Avg Depth", "Success Rate", "Log10 Tree"
        };
        this.tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(tableModel);
        table.setRowHeight(24);
        this.chartCanvas = new BarChartCanvas();

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        topBar.add(new JLabel("Trials per Family:"));
        topBar.add(trialsSpinner);
        topBar.add(runButton);
        topBar.add(statusLabel);

        runButton.addActionListener(e -> runSimulationAsync());

        JSplitPane splitPane = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(table),
                chartCanvas
        );
        splitPane.setDividerLocation(140);

        add(topBar, BorderLayout.NORTH);
        add(splitPane, BorderLayout.CENTER);

        runSimulationAsync();
    }

    private void runSimulationAsync() {
        int trials = (Integer) trialsSpinner.getValue();
        runButton.setEnabled(false);
        statusLabel.setText("Running " + trials + " simulation trials per game family...");

        SwingWorker<ComparativeReport, Void> worker = new SwingWorker<>() {
            @Override
            protected ComparativeReport doInBackground() {
                return controller.generateComparativeReport(trials, 2026L);
            }

            @Override
            protected void done() {
                try {
                    latestReport = get();
                    refreshDisplay(latestReport);
                    statusLabel.setText("Complete — Highest Tree Complexity: "
                            + latestReport.highestComplexityIndex().getDisplayName());
                } catch (Exception ex) {
                    statusLabel.setText("Simulation failed: " + ex.getMessage());
                } finally {
                    runButton.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private void refreshDisplay(ComparativeReport report) {
        tableModel.setRowCount(0);
        for (GameMetrics m : report.metricsList()) {
            double tree = controller.calculateTreeComplexityScore(m);
            tableModel.addRow(new Object[]{
                    m.family().getDisplayName(),
                    String.format(Locale.US, "%.2f", m.averageBranchingFactor()),
                    String.format(Locale.US, "%.3f", m.informationVisibility()),
                    String.format(Locale.US, "%.2f", m.averageDecisionDepth()),
                    String.format(Locale.US, "%.3f", m.primarySuccessMetric()),
                    String.format(Locale.US, "%.3f", tree)
            });
        }
        chartCanvas.repaint();
    }

    private class BarChartCanvas extends JPanel {

        private final Color[] seriesColors = {
                new Color(46, 125, 50),
                new Color(25, 118, 210),
                new Color(245, 124, 0)
        };

        BarChartCanvas() {
            setBackground(Color.WHITE);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (latestReport == null) {
                return;
            }
            List<GameMetrics> list = latestReport.metricsList();
            String[] metricLabels = {"Info Visibility (%)", "Success Rate (%)", "Branching (x10)"};

            int padLeft = 60;
            int padRight = 40;
            int padBottom = 60;
            int maxLegendX = Math.max(padLeft + 300, getWidth() - padRight);

            // Title
            g.setColor(Color.DARK_GRAY);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            g.drawString("Cross-Family Normalized Metrics Comparison (0–100 Scale)", padLeft, 24);

            // Legend with dynamic FontMetrics spacing and wrap fallback
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            FontMetrics fm = g.getFontMetrics();
            int lx = padLeft;
            int ly = 34;
            int rowHeight = 18;
            int itemGap = 24;

            for (int i = 0; i < list.size(); i++) {
                String label = list.get(i).family().getDisplayName();
                int itemWidth = 18 + fm.stringWidth(label);
                if (lx > padLeft && lx + itemWidth > maxLegendX) {
                    lx = padLeft;
                    ly += rowHeight;
                }
                g.setColor(seriesColors[i % seriesColors.length]);
                g.fillRect(lx, ly, 12, 12);
                g.setColor(Color.DARK_GRAY);
                g.drawString(label, lx + 18, ly + 10);
                lx += itemWidth + itemGap;
            }

            int padTop = ly + 26;
            int chartH = Math.max(120, getHeight() - padTop - padBottom);
            int chartW = Math.max(300, getWidth() - padLeft - padRight);

            // Axes
            int baseY = padTop + chartH;
            g.setColor(new Color(210, 210, 210));
            for (int tick = 0; tick <= 100; tick += 25) {
                int ty = baseY - (int) (chartH * (tick / 100.0));
                g.drawLine(padLeft, ty, padLeft + chartW, ty);
                g.setColor(Color.GRAY);
                g.drawString(String.valueOf(tick), padLeft - 32, ty + 4);
                g.setColor(new Color(210, 210, 210));
            }
            g.setColor(Color.DARK_GRAY);
            g.drawLine(padLeft, padTop, padLeft, baseY);
            g.drawLine(padLeft, baseY, padLeft + chartW, baseY);

            // Grouped Bars
            int groupWidth = chartW / metricLabels.length;
            int barWidth = Math.min(34, (groupWidth - 36) / Math.max(1, list.size()));

            for (int mIdx = 0; mIdx < metricLabels.length; mIdx++) {
                int gx = padLeft + mIdx * groupWidth + 24;
                for (int sIdx = 0; sIdx < list.size(); sIdx++) {
                    GameMetrics m = list.get(sIdx);
                    double rawValue = switch (mIdx) {
                        case 0 -> m.informationVisibility() * 100.0;
                        case 1 -> m.primarySuccessMetric() * 100.0;
                        default -> Math.min(100.0, m.averageBranchingFactor() * 10.0);
                    };
                    int bh = (int) (chartH * Math.max(0.0, Math.min(100.0, rawValue)) / 100.0);
                    int bx = gx + sIdx * (barWidth + 6);
                    int by = baseY - bh;

                    g.setColor(seriesColors[sIdx % seriesColors.length]);
                    g.fillRect(bx, by, barWidth, bh);

                    g.setColor(Color.DARK_GRAY);
                    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
                    g.drawString(String.format(Locale.US, "%.0f", rawValue), bx + 4, by - 4);
                }
                g.setColor(Color.DARK_GRAY);
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                g.drawString(metricLabels[mIdx], gx, baseY + 20);
            }
        }
    }
}