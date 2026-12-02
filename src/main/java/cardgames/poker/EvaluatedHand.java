package cardgames.poker;

import java.util.List;
import java.util.Objects;

/**
 * Immutable evaluation result of a 5-card or 7-card Poker hand supporting
 * lexicographical tie-breaking via ordered kickers.
 *
 * @param category    the primary hand rank category
 * @param tieBreakers ordered list of rank values (most significant group or kicker first)
 */
public record EvaluatedHand(HandCategory category, List<Integer> tieBreakers) implements Comparable<EvaluatedHand> {

    public EvaluatedHand {
        Objects.requireNonNull(category, "HandCategory cannot be null");
        Objects.requireNonNull(tieBreakers, "tieBreakers cannot be null");
        tieBreakers = List.copyOf(tieBreakers);
    }

    @Override
    public int compareTo(EvaluatedHand other) {
        int catCmp = Integer.compare(this.category.getStrength(), other.category.getStrength());
        if (catCmp != 0) {
            return catCmp;
        }
        int limit = Math.min(this.tieBreakers.size(), other.tieBreakers.size());
        for (int i = 0; i < limit; i++) {
            int cmp = Integer.compare(this.tieBreakers.get(i), other.tieBreakers.get(i));
            if (cmp != 0) {
                return cmp;
            }
        }
        return 0;
    }
}