package cardgames.core.domain;

import java.util.Map;
import java.util.Objects;

/**
 * Standardized telemetry model produced by each game module's analyzer for cross-family comparison.
 *
 * @param family                 the card game family
 * @param averageBranchingFactor mean number of legal actions per decision point
 * @param informationVisibility  mean ratio of visible cards to total deck size [0.0 to 1.0]
 * @param averageDecisionDepth   mean number of decision plies per complete game or hand
 * @param primarySuccessMetric   foundation progress, benchmark equity, or contract fulfillment rate [0.0 to 1.0]
 * @param domainSpecificMetrics  key-value map of family-specific statistics
 */
public record GameMetrics(
        GameFamily family,
        double averageBranchingFactor,
        double informationVisibility,
        double averageDecisionDepth,
        double primarySuccessMetric,
        Map<String, Double> domainSpecificMetrics
) {
    public GameMetrics {
        Objects.requireNonNull(family, "GameFamily cannot be null");
        Objects.requireNonNull(domainSpecificMetrics, "domainSpecificMetrics cannot be null");
        domainSpecificMetrics = Map.copyOf(domainSpecificMetrics);
    }
}
