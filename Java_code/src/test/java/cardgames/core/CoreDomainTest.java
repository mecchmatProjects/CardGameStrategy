package cardgames.core;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Hand;
import cardgames.core.domain.Rank;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CoreDomainTest {

    @Test
    @DisplayName("Standard 52-card and Preferans 32-card decks initialize with exact counts")
    void testDeckCreationAndDealing() {
        Deck standardDeck = Deck.createStandard52Deck();
        assertEquals(52, standardDeck.size());

        Deck preferansDeck = Deck.createPreferans32Deck();
        assertEquals(32, preferansDeck.size());

        preferansDeck.shuffle(new Random(42L));
        assertEquals(10, preferansDeck.deal(10).size());
        assertEquals(22, preferansDeck.size());

        assertThrows(GameStateException.class, () -> preferansDeck.deal(25));
    }

    @Test
    @DisplayName("Suit opposite color logic and Card natural ordering behave deterministically")
    void testCardAndHandOperations() {
        Card aceSpades = new Card(Rank.ACE, Suit.SPADES);
        Card kingHearts = new Card(Rank.KING, Suit.HEARTS);
        assertTrue(aceSpades.suit().isOppositeColor(kingHearts.suit()));
        assertTrue(aceSpades.compareTo(kingHearts) > 0);

        Hand hand = new Hand();
        hand.addCard(aceSpades);
        hand.addCard(kingHearts);
        assertTrue(hand.hasSuit(Suit.SPADES));
        assertFalse(hand.hasSuit(Suit.DIAMONDS));

        hand.sort();
        assertEquals(kingHearts, hand.getCards().get(0));
        hand.removeCard(kingHearts);
        assertEquals(1, hand.size());
        assertThrows(GameStateException.class, () -> hand.removeCard(kingHearts));
    }
}
