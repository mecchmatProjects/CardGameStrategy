package cardgames.core.domain;

import cardgames.core.exception.GameStateException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Represents a mutable deck of cards supporting both 52-card (Poker/Solitaire)
 * and 32-card Preferans (7 through Ace) configurations.
 */
public class Deck {

    private final Deque<Card> cards;

    private Deck(List<Card> initialCards) {
        this.cards = new ArrayDeque<>(initialCards);
    }

    /**
     * Creates a standard 52-card deck.
     *
     * @return a new unshuffled 52-card Deck
     */
    public static Deck createStandard52Deck() {
        List<Card> list = new ArrayList<>(52);
        for (Suit suit : Suit.values()) {
            for (Rank rank : Rank.values()) {
                list.add(new Card(rank, suit));
            }
        }
        return new Deck(list);
    }

    /**
     * Creates a 32-card Preferans deck containing ranks 7 through Ace across all 4 suits.
     *
     * @return a new unshuffled 32-card Deck
     */
    public static Deck createPreferans32Deck() {
        List<Card> list = new ArrayList<>(32);
        for (Suit suit : Suit.values()) {
            for (Rank rank : Rank.values()) {
                if (rank.getNumericValue() >= Rank.SEVEN.getNumericValue()) {
                    list.add(new Card(rank, suit));
                }
            }
        }
        return new Deck(list);
    }

    /**
     * Shuffles the remaining cards using the supplied Random instance.
     *
     * @param random PRNG instance for reproducible or randomized shuffling
     */
    public void shuffle(Random random) {
        Objects.requireNonNull(random, "Random instance must not be null");
        List<Card> temp = new ArrayList<>(cards);
        Collections.shuffle(temp, random);
        cards.clear();
        cards.addAll(temp);
    }

    /**
     * Draws a single card from the top of the deck.
     *
     * @return the drawn Card
     * @throws GameStateException if the deck is empty
     */
    public Card draw() {
        if (cards.isEmpty()) {
            throw new GameStateException("Cannot draw from an empty deck.");
        }
        return cards.removeFirst();
    }

    /**
     * Deals a fixed number of cards from the top of the deck.
     *
     * @param count number of cards to deal
     * @return list of dealt cards
     * @throws GameStateException if count is negative or exceeds remaining cards
     */
    public List<Card> deal(int count) {
        if (count < 0 || cards.size() < count) {
            throw new GameStateException("Insufficient cards in deck to deal " + count + " cards.");
        }
        List<Card> dealt = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            dealt.add(draw());
        }
        return dealt;
    }

    /**
     * @return number of remaining cards in the deck
     */
    public int size() {
        return cards.size();
    }

    /**
     * @return true if no cards remain in the deck
     */
    public boolean isEmpty() {
        return cards.isEmpty();
    }
}
