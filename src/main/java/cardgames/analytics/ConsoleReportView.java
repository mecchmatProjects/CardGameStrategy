package cardgames.analytics;

import cardgames.core.domain.GameMetrics;

import java.util.Locale;

/**
 * MVC View responsible for formatting the Cross-Family Comparative Analysis Report
 * as a tabular ASCII report for CLI output.
 */
public class ConsoleReportView {

    /**
     * Formats the ComparativeReport into a multi-section tabular report string.
     *
     * @param report     compiled ComparativeReport
     * @param controller controller used for complexity score calculation
     * @return formatted ASCII report
     */
    public String renderReport(
            CrossFamilyAnalysisController.ComparativeReport report,
            CrossFamilyAnalysisController controller
    ) {
        StringBuilder sb = new StringBuilder();
        String border = "+------------------------------------------+-----------+-----------+-----------+------------+--------------+";

        sb.append("============================================================================================================\n");
        sb.append("                     CARD GAMES SYSTEM - CROSS-FAMILY COMPARATIVE ANALYTICS REPORT                          \n");
        sb.append("============================================================================================================\n");
        sb.append(border).append("\n");
        sb.append(String.format(Locale.US,
                "| %-40s | %-9s | %-9s | %-9s | %-10s | %-12s |\n",
                "Card Game Family", "Branching", "Info Vis", "Avg Depth", "Success Rt", "Log10 Tree"));
        sb.append(border).append("\n");

        for (GameMetrics m : report.metricsList()) {
            double complexity = controller.calculateTreeComplexityScore(m);
            sb.append(String.format(Locale.US,
                    "| %-40s | %9.2f | %9.3f | %9.2f | %10.3f | %12.3f |\n",
                    m.family().getDisplayName(),
                    m.averageBranchingFactor(),
                    m.informationVisibility(),
                    m.averageDecisionDepth(),
                    m.primarySuccessMetric(),
                    complexity));
        }
        sb.append(border).append("\n\n");

        sb.append("--- DOMAIN-SPECIFIC TELEMETRY BREAKDOWN ---\n");
        for (GameMetrics m : report.metricsList()) {
            sb.append("* ").append(m.family().getDisplayName()).append(": ");
            m.domainSpecificMetrics().forEach((k, v) ->
                    sb.append(String.format(Locale.US, "[%s = %.4f] ", k, v)));
            sb.append("\n");
        }

        sb.append("\n--- TAXONOMIC CONCLUSION ---\n");
        sb.append("Highest Decision-Tree Complexity: ").append(report.highestComplexityIndex().getDisplayName()).append("\n");
        return sb.toString();
    }
}