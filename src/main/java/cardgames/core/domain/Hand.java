package cardgames.core.domain;

import cardgames.core.exception.GameStateException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Implements a player's hand.
 */
public class Hand {

    private final List<Card> cards = new ArrayList<>();

    /**
     * Adds a single card to the hand.
     *
     * @param card card to add
     */
    public void addCard(Card card) {
        cards.add(Objects.requireNonNull(card, "Card cannot be null"));
    }

    /**
     * Adds multiple cards to the hand.
     *
     * @param newCards collection of cards to add
     */
    public void addCards(List<Card> newCards) {
        Objects.requireNonNull(newCards, "Cards list cannot be null");
        newCards.forEach(this::addCard);
    }

    /**
     * Removes a specific card from the hand.
     *
     * @param card card to remove
     * @throws GameStateException if the card is not present in the hand
     */
    public void removeCard(Card card) {
        if (!cards.remove(card)) {
            throw new GameStateException("Card " + card + " is not present in hand.");
        }
    }

    /**
     * Checks if the hand contains at least one card of the specified suit.
     *
     * @param suit suit to look for
     * @return true if present
     */
    public boolean hasSuit(Suit suit) {
        return cards.stream().anyMatch(c -> c.suit() == suit);
    }

    /**
     * Sorts the hand in ascending order.
     */
    public void sort() {
        Collections.sort(cards);
    }

    /**
     * @return unmodifiable view of the cards in the hand
     */
    public List<Card> getCards() {
        return Collections.unmodifiableList(cards);
    }

    /**
     * @return number of cards currently in the hand
     */
    public int size() {
        return cards.size();
    }

    /**
     * Clears all cards from the hand.
     */
    public void clear() {
        cards.clear();
    }
}
