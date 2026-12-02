package cardgames;

import cardgames.analytics.ConsoleReportView;
import cardgames.analytics.CrossFamilyAnalysisController;
import cardgames.poker.PokerAnalyticsEngine;
import cardgames.preferans.PreferansAnalyzer;
import cardgames.solitaire.SolitaireAnalyzer;

/**
 * Main entry point executing the cross-family simulation suite
 * and printing the comparative analytics report.
 */
public class ApplicationMain {

    public static void main(String[] args) {
        CrossFamilyAnalysisController controller = new CrossFamilyAnalysisController(
                new SolitaireAnalyzer(),
                new PokerAnalyticsEngine(),
                new PreferansAnalyzer()
        );
        ConsoleReportView view = new ConsoleReportView();

        CrossFamilyAnalysisController.ComparativeReport report =
                controller.generateComparativeReport(200, 2026L);

        System.out.println(view.renderReport(report, controller));
    }
}