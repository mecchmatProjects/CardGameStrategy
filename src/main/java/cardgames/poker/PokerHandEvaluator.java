package cardgames.poker;

import cardgames.core.domain.Card;
import cardgames.core.domain.Rank;
import cardgames.core.exception.GameStateException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Poker hand evaluator supporting 5-card exact evaluation and
 * 7-card Texas Hold'em best-5-of-7 combinatorics (C(7,5) = 21 subsets).
 */
public class PokerHandEvaluator {

    /**
     * Evaluates a 5-to-7 card collection and returns the highest-ranking 5-card hand.
     *
     * @param cards list of 5, 6, or 7 distinct cards
     * @return best EvaluatedHand
     */
    public EvaluatedHand evaluateBestHand(List<Card> cards) {
        validateDistinctCards(cards, 5, 7);
        if (cards.size() == 5) {
            return evaluateFiveCardHand(cards);
        }
        List<List<Card>> combinations = new ArrayList<>();
        generateFiveCardSubsets(cards, 0, new ArrayList<>(5), combinations);

        return combinations.stream()
                .map(this::evaluateFiveCardHand)
                .max(Comparator.naturalOrder())
                .orElseThrow();
    }

    /**
     * Evaluates an exact 5-card poker hand, including Ace-low Wheel Straight (A-2-3-4-5) detection.
     *
     * @param fiveCards list of exactly 5 distinct cards
     * @return EvaluatedHand with category and tie-breaker kickers
     */
    public EvaluatedHand evaluateFiveCardHand(List<Card> fiveCards) {
        validateDistinctCards(fiveCards, 5, 5);

        boolean isFlush = fiveCards.stream().map(Card::suit).distinct().count() == 1;

        List<Integer> sortedRanksDesc = fiveCards.stream()
                .map(c -> c.rank().getNumericValue())
                .sorted(Comparator.reverseOrder())
                .toList();

        boolean isWheelStraight = sortedRanksDesc.equals(List.of(14, 5, 4, 3, 2));
        boolean isRegularStraight = isConsecutiveDescending(sortedRanksDesc);
        boolean isStraight = isWheelStraight || isRegularStraight;

        int straightHighCard = isWheelStraight ? 5 : sortedRanksDesc.get(0);

        if (isFlush && isStraight) {
            if (straightHighCard == Rank.ACE.getNumericValue()) {
                return new EvaluatedHand(HandCategory.ROYAL_FLUSH, List.of(14));
            }
            return new EvaluatedHand(HandCategory.STRAIGHT_FLUSH, List.of(straightHighCard));
        }

        Map<Integer, Long> counts = fiveCards.stream()
                .collect(Collectors.groupingBy(c -> c.rank().getNumericValue(), Collectors.counting()));

        List<Map.Entry<Integer, Long>> sortedGroups = counts.entrySet().stream()
                .sorted((a, b) -> {
                    int freqCmp = Long.compare(b.getValue(), a.getValue());
                    return freqCmp != 0 ? freqCmp : Integer.compare(b.getKey(), a.getKey());
                })
                .toList();

        List<Integer> tieBreakers = sortedGroups.stream()
                .map(Map.Entry::getKey)
                .toList();

        long highestGroupCount = sortedGroups.get(0).getValue();
        long secondGroupCount = sortedGroups.size() > 1 ? sortedGroups.get(1).getValue() : 0;

        if (highestGroupCount == 4) {
            return new EvaluatedHand(HandCategory.FOUR_OF_A_KIND, tieBreakers);
        }
        if (highestGroupCount == 3 && secondGroupCount == 2) {
            return new EvaluatedHand(HandCategory.FULL_HOUSE, tieBreakers);
        }
        if (isFlush) {
            return new EvaluatedHand(HandCategory.FLUSH, sortedRanksDesc);
        }
        if (isStraight) {
            return new EvaluatedHand(HandCategory.STRAIGHT, List.of(straightHighCard));
        }
        if (highestGroupCount == 3) {
            return new EvaluatedHand(HandCategory.THREE_OF_A_KIND, tieBreakers);
        }
        if (highestGroupCount == 2 && secondGroupCount == 2) {
            return new EvaluatedHand(HandCategory.TWO_PAIR, tieBreakers);
        }
        if (highestGroupCount == 2) {
            return new EvaluatedHand(HandCategory.ONE_PAIR, tieBreakers);
        }
        return new EvaluatedHand(HandCategory.HIGH_CARD, sortedRanksDesc);
    }

    private void validateDistinctCards(List<Card> cards, int minSize, int maxSize) {
        if (cards == null || cards.size() < minSize || cards.size() > maxSize) {
            throw new GameStateException("Poker evaluation requires between " + minSize + " and " + maxSize + " cards.");
        }
        if (cards.stream().anyMatch(Objects::isNull)) {
            throw new GameStateException("Poker hand must not contain null cards.");
        }
        if (cards.stream().distinct().count() != cards.size()) {
            throw new GameStateException("Duplicate cards detected in poker hand.");
        }
    }

    private boolean isConsecutiveDescending(List<Integer> sortedDesc) {
        for (int i = 0; i < sortedDesc.size() - 1; i++) {
            if (sortedDesc.get(i) - sortedDesc.get(i + 1) != 1) {
                return false;
            }
        }
        return true;
    }

    private void generateFiveCardSubsets(
            List<Card> source,
            int offset,
            List<Card> current,
            List<List<Card>> output
    ) {
        if (current.size() == 5) {
            output.add(new ArrayList<>(current));
            return;
        }
        for (int i = offset; i <= source.size() - (5 - current.size()); i++) {
            current.add(source.get(i));
            generateFiveCardSubsets(source, i + 1, current, output);
            current.remove(current.size() - 1);
        }
    }
}
