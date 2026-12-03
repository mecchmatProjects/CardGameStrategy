package cardgames.analytics;

import cardgames.core.domain.GameFamily;
import cardgames.core.domain.GameMetrics;
import cardgames.poker.PokerAnalyticsEngine;
import cardgames.preferans.PreferansAnalyzer;
import cardgames.solitaire.SolitaireAnalyzer;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * MVC Controller and Cross-Family Aggregation Service that orchestrates simulations
 * across Solitaire, Poker, and Preferans and computes comparative complexity indices.
 */
public class CrossFamilyAnalysisController {

    /**
     * Aggregated comparative report model passed to the MVC View.
     *
     * @param metricsList            list of metrics for all evaluated game families
     * @param highestComplexityIndex family with the largest state-space tree approximation
     */
    public record ComparativeReport(
            List<GameMetrics> metricsList,
            GameFamily highestComplexityIndex
    ) {
        public ComparativeReport {
            Objects.requireNonNull(metricsList, "metricsList cannot be null");
            Objects.requireNonNull(highestComplexityIndex, "highestComplexityIndex cannot be null");
        }
    }

    private final SolitaireAnalyzer solitaireAnalyzer;
    private final PokerAnalyticsEngine pokerAnalyticsEngine;
    private final PreferansAnalyzer preferansAnalyzer;

    public CrossFamilyAnalysisController(
            SolitaireAnalyzer solitaireAnalyzer,
            PokerAnalyticsEngine pokerAnalyticsEngine,
            PreferansAnalyzer preferansAnalyzer
    ) {
        this.solitaireAnalyzer = Objects.requireNonNull(solitaireAnalyzer);
        this.pokerAnalyticsEngine = Objects.requireNonNull(pokerAnalyticsEngine);
        this.preferansAnalyzer = Objects.requireNonNull(preferansAnalyzer);
    }

    /**
     * Executes simulations across all three card game families and compiles a ComparativeReport.
     *
     * @param simulationTrials number of trials per family
     * @param seed             deterministic seed
     * @return ComparativeReport containing cross-family metrics and complexity ranking
     */
    public ComparativeReport generateComparativeReport(int simulationTrials, long seed) {
        GameMetrics solitaireMetrics = solitaireAnalyzer.runSimulationAnalysis(simulationTrials, seed);
        GameMetrics pokerMetrics = pokerAnalyticsEngine.generateFamilyMetrics(simulationTrials, seed);
        GameMetrics preferansMetrics = preferansAnalyzer.runSimulationAnalysis(simulationTrials, seed);

        List<GameMetrics> all = List.of(solitaireMetrics, pokerMetrics, preferansMetrics);

        GameFamily highestComplexity = all.stream()
                .max(Comparator.comparingDouble(this::calculateTreeComplexityScore))
                .map(GameMetrics::family)
                .orElseThrow();

        return new ComparativeReport(all, highestComplexity);
    }

    /**
     * Approximates log10 game-tree complexity as: averageDecisionDepth * log10(averageBranchingFactor).
     *
     * @param metrics GameMetrics instance
     * @return logarithmic game-tree complexity index
     */
    public double calculateTreeComplexityScore(GameMetrics metrics) {
        if (metrics.averageBranchingFactor() <= 1.0) {
            return 0.0;
        }
        return metrics.averageDecisionDepth() * Math.log10(metrics.averageBranchingFactor());
    }
}