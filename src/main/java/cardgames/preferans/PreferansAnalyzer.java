package cardgames.preferans;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.GameFamily;
import cardgames.core.domain.GameMetrics;
import cardgames.core.domain.Hand;
import cardgames.core.domain.Suit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Analytical engine for Classic Preferans that simulates 3-player deals,
 * evaluates constrained trick-taking move trees, and produces standardized GameMetrics.
 */
public class PreferansAnalyzer {

    /**
     * Simulates a series of 3-player Preferans deals to compute contract success rate,
     * average legal branching factor, and mean declarer tricks won.
     *
     * @param deals number of complete 10-trick deals to simulate
     * @param seed  deterministic PRNG seed
     * @return GameMetrics for the Preferans family
     */
    public GameMetrics runSimulationAnalysis(int deals, long seed) {
        if (deals <= 0) {
            throw new IllegalArgumentException("Deals count must be positive.");
        }
        Random random = new Random(seed);
        int fulfilledContracts = 0;
        double totalBranching = 0.0;
        double totalDeclarerTricks = 0.0;
        PreferansContract contract = PreferansContract.SIX_SPADES;
        Suit trump = contract.getTrumpSuit();

        for (int d = 0; d < deals; d++) {
            Deck deck = Deck.createPreferans32Deck();
            deck.shuffle(random);

            List<PreferansGameEngine.PreferansPlayer> players = List.of(
                    new PreferansGameEngine.PreferansPlayer("North"),
                    new PreferansGameEngine.PreferansPlayer("East"),
                    new PreferansGameEngine.PreferansPlayer("South")
            );

            PreferansGameEngine engine = new PreferansGameEngine(deck, players);
            engine.submitBid(0, contract);

            // Sort combined 12 cards (10 hand + 2 widow) to discard the two weakest non-trump cards first
            List<Card> pool = new ArrayList<>(players.get(0).getHand().getCards());
            pool.addAll(engine.getWidow());
            pool.sort(Comparator
                    .comparing((Card c) -> c.suit() == trump ? 1 : 0)
                    .thenComparingInt(c -> c.rank().getNumericValue()));
            engine.claimWidowAndDiscard(pool.get(0), pool.get(1));

            int leader = 0;
            int legalChoicesSum = 0;
            int decisionPoints = 0;

            for (int trick = 0; trick < 10; trick++) {
                Card[] played = new Card[3];
                Suit ledSuit = null;

                for (int offset = 0; offset < 3; offset++) {
                    int pIdx = (leader + offset) % 3;
                    Hand hand = players.get(pIdx).getHand();
                    final Suit currentLed = ledSuit;

                    List<Card> legalCards = hand.getCards().stream()
                            .filter(c -> engine.isValidPlay(hand, c, currentLed, trump))
                            .toList();

                    legalChoicesSum += legalCards.size();
                    decisionPoints++;

                    Card chosen = selectHeuristicCard(legalCards, currentLed, trump);
                    played[offset] = chosen;
                    if (offset == 0) {
                        ledSuit = chosen.suit();
                    }
                }
                leader = engine.playTrick(leader, played[0], played[1], played[2]);
            }

            engine.scoreDeal();
            int declarerTricks = players.get(0).getTricksWon();
            totalDeclarerTricks += declarerTricks;
            if (declarerTricks >= contract.getRequiredTricks()) {
                fulfilledContracts++;
            }
            totalBranching += (double) legalChoicesSum / decisionPoints;
        }

        double contractSuccessRate = (double) fulfilledContracts / deals;
        double avgBranching = totalBranching / deals;
        double avgDeclarerTricks = totalDeclarerTricks / deals;

        Map<String, Double> domainStats = new LinkedHashMap<>();
        domainStats.put("SixSpadesContractSuccessRate", contractSuccessRate);
        domainStats.put("AverageDeclarerTricks", avgDeclarerTricks);
        domainStats.put("MeanConstrainedBranching", avgBranching);

        // Declarer sees 12/32 cards at trick 1, rising by 2 defender cards per trick -> mean 21/32 (~0.656)
        double meanDeclarerVisibility = 21.0 / 32.0;

        return new GameMetrics(
                GameFamily.PREFERANS,
                avgBranching,
                meanDeclarerVisibility,
                10.00,
                contractSuccessRate,
                domainStats
        );
    }

    private Card selectHeuristicCard(List<Card> legalCards, Suit ledSuit, Suit trump) {
        boolean isDiscard = ledSuit != null
                && legalCards.get(0).suit() != ledSuit
                && legalCards.get(0).suit() != trump;
        if (isDiscard) {
            return legalCards.stream().min(Comparator.naturalOrder()).orElseThrow();
        }
        return legalCards.stream().max(Comparator.naturalOrder()).orElseThrow();
    }
}