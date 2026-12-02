package cardgames.poker;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.GameFamily;
import cardgames.core.domain.GameMetrics;
import cardgames.core.domain.Rank;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Provides quantitative Poker analytics including Monte Carlo hand equity calculation,
 * pot odds evaluation, expected value (EV), and cross-family GameMetrics generation.
 */
public class PokerAnalyticsEngine {

    private final PokerHandEvaluator evaluator = new PokerHandEvaluator();

    /**
     * Calculates the pot odds ratio required to justify a call: callAmount / (currentPot + callAmount).
     *
     * @param currentPot current chips in the pot before calling
     * @param callAmount cost to call the current bet
     * @return required minimum equity in range [0.0, 1.0]
     */
    public double calculatePotOdds(double currentPot, double callAmount) {
        if (currentPot < 0 || callAmount < 0 || (currentPot + callAmount) == 0) {
            throw new GameStateException("Invalid pot or call amount for pot odds calculation.");
        }
        return callAmount / (currentPot + callAmount);
    }

    /**
     * Calculates the Expected Value (EV) of calling a bet given an estimated win equity.
     *
     * @param equity     win probability [0.0, 1.0]
     * @param currentPot pot size prior to calling
     * @param callAmount cost to call
     * @return expected chip value of the call
     */
    public double calculateExpectedValue(double equity, double currentPot, double callAmount) {
        return (equity * currentPot) - ((1.0 - equity) * callAmount);
    }

    /**
     * Runs a Monte Carlo simulation to estimate a player's showdown equity (win + split share)
     * given known hole cards, visible community cards, and number of opponents.
     *
     * @param heroHoleCards  2 distinct hole cards held by hero
     * @param communityCards 0 to 5 distinct currently visible board cards (disjoint from hole cards)
     * @param numOpponents   number of active opponents (1 to 8)
     * @param iterations     number of Monte Carlo rollouts
     * @param seed           deterministic PRNG seed
     * @return estimated equity in [0.0, 1.0]
     */
    public double calculateMonteCarloEquity(
            List<Card> heroHoleCards,
            List<Card> communityCards,
            int numOpponents,
            int iterations,
            long seed
    ) {
        if (heroHoleCards == null || heroHoleCards.size() != 2 || heroHoleCards.stream().anyMatch(Objects::isNull)) {
            throw new GameStateException("Hero must have exactly 2 non-null hole cards.");
        }
        if (communityCards == null || communityCards.size() > 5 || communityCards.stream().anyMatch(Objects::isNull)) {
            throw new GameStateException("Community cards must contain 0 to 5 non-null cards.");
        }
        if (numOpponents < 1 || numOpponents > 8 || iterations <= 0) {
            throw new GameStateException("Invalid opponent count or iteration count.");
        }

        Set<Card> knownCards = new HashSet<>(heroHoleCards);
        knownCards.addAll(communityCards);
        if (knownCards.size() != heroHoleCards.size() + communityCards.size()) {
            throw new GameStateException("Duplicate or overlapping cards detected between hole and community cards.");
        }

        List<Card> remainingStub = Deck.createStandard52Deck().deal(52).stream()
                .filter(c -> !knownCards.contains(c))
                .toList();

        Random random = new Random(seed);
        double totalEquityPoints = 0.0;
        int missingBoardCards = 5 - communityCards.size();

        for (int i = 0; i < iterations; i++) {
            List<Card> pool = new ArrayList<>(remainingStub);
            Collections.shuffle(pool, random);

            int cursor = 0;
            List<Card> simulatedBoard = new ArrayList<>(communityCards);
            for (int b = 0; b < missingBoardCards; b++) {
                simulatedBoard.add(pool.get(cursor++));
            }

            List<Card> heroSeven = new ArrayList<>(simulatedBoard);
            heroSeven.addAll(heroHoleCards);
            EvaluatedHand heroEval = evaluator.evaluateBestHand(heroSeven);

            boolean beaten = false;
            int tiedOpponents = 0;

            for (int opp = 0; opp < numOpponents; opp++) {
                List<Card> oppSeven = new ArrayList<>(simulatedBoard);
                oppSeven.add(pool.get(cursor++));
                oppSeven.add(pool.get(cursor++));
                EvaluatedHand oppEval = evaluator.evaluateBestHand(oppSeven);

                int cmp = oppEval.compareTo(heroEval);
                if (cmp > 0) {
                    beaten = true;
                    break;
                } else if (cmp == 0) {
                    tiedOpponents++;
                }
            }

            if (!beaten) {
                totalEquityPoints += 1.0 / (1 + tiedOpponents);
            }
        }

        return totalEquityPoints / iterations;
    }

    /**
     * Generates cross-family comparative metrics for Texas Hold'em Poker.
     *
     * @param simulations number of Monte Carlo iterations for benchmark equity
     * @param seed        PRNG seed
     * @return GameMetrics for the Gambling/Poker family
     */
    public GameMetrics generateFamilyMetrics(int simulations, long seed) {
        List<Card> pocketAces = List.of(
                new Card(Rank.ACE, Suit.SPADES),
                new Card(Rank.ACE, Suit.HEARTS)
        );
        double pocketAcesThreeWayEquity = calculateMonteCarloEquity(pocketAces, List.of(), 2, simulations, seed);
        double samplePotOdds = calculatePotOdds(100.0, 50.0);

        Map<String, Double> domainStats = new LinkedHashMap<>();
        domainStats.put("PocketAcesThreeWayEquity", pocketAcesThreeWayEquity);
        domainStats.put("HalfPotCallOddsRequirement", samplePotOdds);
        domainStats.put("CombinatorialSubsetsPerPlayer", 21.0);

        // Mean visible fraction across the 4 streets: (2 + 5 + 6 + 7) / (4 * 52) = 20 / 208 (~0.096)
        double meanStreetVisibility = (2.0 + 5.0 + 6.0 + 7.0) / (4.0 * 52.0);

        // Discrete betting-action abstraction: Fold, Check/Call, 2 Raise sizing tiers (~3.8 avg legal choices)
        return new GameMetrics(
                GameFamily.POKER,
                3.80,
                meanStreetVisibility,
                4.00,
                pocketAcesThreeWayEquity,
                domainStats
        );
    }
}