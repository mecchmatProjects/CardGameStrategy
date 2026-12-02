package cardgames.core.domain;

import java.util.Objects;

/**
 * Immutable playing card defined by its rank and suit.
 *
 * @param rank the rank of the card
 * @param suit the suit of the card
 */
public record Card(Rank rank, Suit suit) implements Comparable<Card> {

    public Card {
        Objects.requireNonNull(rank, "Card rank must not be null");
        Objects.requireNonNull(suit, "Card suit must not be null");
    }

    @Override
    public int compareTo(Card other) {
        int rankComparison = Integer.compare(this.rank.getNumericValue(), other.rank.getNumericValue());
        if (rankComparison != 0) {
            return rankComparison;
        }
        return Integer.compare(this.suit.getPreferansOrder(), other.suit.getPreferansOrder());
    }

    @Override
    public String toString() {
        return rank.getLabel() + suit.getSymbol();
    }
}
