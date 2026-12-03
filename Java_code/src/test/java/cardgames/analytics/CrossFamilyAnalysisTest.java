package cardgames.analytics;

import cardgames.poker.PokerAnalyticsEngine;
import cardgames.preferans.PreferansAnalyzer;
import cardgames.solitaire.SolitaireAnalyzer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CrossFamilyAnalysisTest {

    @Test
    @DisplayName("CrossFamilyAnalysisController aggregates all 3 game families and renders ASCII report")
    void testCrossFamilyAggregationAndView() {
        CrossFamilyAnalysisController controller = new CrossFamilyAnalysisController(
                new SolitaireAnalyzer(),
                new PokerAnalyticsEngine(),
                new PreferansAnalyzer()
        );
        ConsoleReportView view = new ConsoleReportView();

        CrossFamilyAnalysisController.ComparativeReport report =
                controller.generateComparativeReport(20, 2026L);

        assertEquals(3, report.metricsList().size());
        assertNotNull(report.highestComplexityIndex());

        String rendered = view.renderReport(report, controller);
    }
}
