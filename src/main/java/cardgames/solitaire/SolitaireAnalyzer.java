package cardgames.solitaire;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.GameFamily;
import cardgames.core.domain.GameMetrics;
import cardgames.core.domain.Rank;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * Analytical engine for Klondike Solitaire that executes greedy heuristic rollouts
 * with stock-cycle deadlock detection to measure efficiency, visibility, and progress.
 */
public class SolitaireAnalyzer {

    private static final int MAX_STEPS_PER_GAME = 200;

    private enum StepOutcome {
        PRODUCTIVE, STOCK_DRAW, DEADLOCK
    }

    /**
     * Runs a batch of simulated Klondike games using a deterministic seed and returns
     * standardized cross-family metrics.
     *
     * @param trials number of simulated games to execute
     * @param seed   PRNG seed for reproducibility
     * @return aggregated GameMetrics for the Patience/Solitaire family
     */
    public GameMetrics runSimulationAnalysis(int trials, long seed) {
        if (trials <= 0) {
            throw new IllegalArgumentException("Simulation trials must be positive.");
        }
        Random random = new Random(seed);
        double totalEfficiency = 0.0;
        double totalBranching = 0.0;
        double totalDepth = 0.0;
        double totalVisibility = 0.0;
        double totalFoundationCompletion = 0.0;
        int gamesWon = 0;

        for (int t = 0; t < trials; t++) {
            Deck deck = Deck.createStandard52Deck();
            deck.shuffle(random);
            KlondikeGame game = new KlondikeGame(deck);

            int steps = 0;
            int branchingSamples = 0;
            int branchingSum = 0;
            double visibilitySum = 0.0;
            int consecutiveStockDraws = 0;

            while (steps < MAX_STEPS_PER_GAME && !game.isGameWon()) {
                branchingSum += game.countAvailableLegalMoves();
                visibilitySum += game.getVisibleCardCount() / 52.0;
                branchingSamples++;

                StepOutcome outcome = executeGreedyStep(game);
                if (outcome == StepOutcome.DEADLOCK) {
                    break;
                }
                if (outcome == StepOutcome.STOCK_DRAW) {
                    consecutiveStockDraws++;
                    int fullCycleThreshold = game.getStockSize() + game.getWasteSize() + 1;
                    if (consecutiveStockDraws > fullCycleThreshold) {
                        break;
                    }
                } else {
                    consecutiveStockDraws = 0;
                }
                steps++;
            }

            if (game.isGameWon()) {
                gamesWon++;
            }
            totalEfficiency += game.getMoveEfficiency();
            totalDepth += game.getMaxMoveDepth();
            totalFoundationCompletion += game.getFoundationCardCount() / 52.0;
            totalBranching += branchingSamples == 0 ? 1.0 : (double) branchingSum / branchingSamples;
            totalVisibility += branchingSamples == 0 ? (7.0 / 52.0) : visibilitySum / branchingSamples;
        }

        double avgEfficiency = totalEfficiency / trials;
        double avgBranching = totalBranching / trials;
        double avgDepth = totalDepth / trials;
        double avgVisibility = totalVisibility / trials;
        double avgFoundationRatio = totalFoundationCompletion / trials;
        double winRate = (double) gamesWon / trials;

        Map<String, Double> details = new LinkedHashMap<>();
        details.put("MoveEfficiencyRatio", avgEfficiency);
        details.put("FoundationCompletionRate", avgFoundationRatio);
        details.put("SimulatedWinRate", winRate);

        return new GameMetrics(
                GameFamily.PATIENCE_SOLITAIRE,
                avgBranching,
                avgVisibility,
                avgDepth,
                avgFoundationRatio,
                details
        );
    }

    private StepOutcome executeGreedyStep(KlondikeGame game) {
        for (int col = 0; col < 7; col++) {
            KlondikeGame.TableauPile pile = game.getTableau().get(col);
            if (!pile.isEmpty() && game.canMoveToFoundation(pile.topCard())) {
                game.moveTableauToFoundation(col);
                return StepOutcome.PRODUCTIVE;
            }
        }
        Optional<Card> wasteTop = game.peekWaste();
        if (wasteTop.isPresent() && game.canMoveToFoundation(wasteTop.get())) {
            game.moveWasteToFoundation();
            return StepOutcome.PRODUCTIVE;
        }
        for (int src = 0; src < 7; src++) {
            KlondikeGame.TableauPile pile = game.getTableau().get(src);
            if (!pile.isEmpty()) {
                Card leading = pile.getFaceUp().get(0);
                // Avoid moving a King that already has no face-down cards to another empty column
                if (leading.rank() == Rank.KING && pile.getFaceDownCount() == 0) {
                    continue;
                }
                for (int dst = 0; dst < 7; dst++) {
                    if (src != dst && game.canMoveToTableau(leading, dst)) {
                        game.moveTableauToTableau(src, pile.getFaceUp().size(), dst);
                        return StepOutcome.PRODUCTIVE;
                    }
                }
            }
        }
        if (wasteTop.isPresent()) {
            for (int dst = 0; dst < 7; dst++) {
                if (game.canMoveToTableau(wasteTop.get(), dst)) {
                    game.moveWasteToTableau(dst);
                    return StepOutcome.PRODUCTIVE;
                }
            }
        }
        if (!game.isStockEmpty() || !game.isWasteEmpty()) {
            game.drawFromStock();
            return StepOutcome.STOCK_DRAW;
        }
        return StepOutcome.DEADLOCK;
    }
}
