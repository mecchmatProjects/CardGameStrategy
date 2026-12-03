package cardgames.preferans;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Hand;
import cardgames.core.domain.Rank;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class PreferansEngineTest {

    @Test
    @DisplayName("Preferans enforces mandatory suit following and mandatory trump when void in led suit")
    void testMandatorySuitAndTrumpValidation() {
        Deck deck = Deck.createPreferans32Deck();
        List<PreferansGameEngine.PreferansPlayer> players = List.of(
                new PreferansGameEngine.PreferansPlayer("P1"),
                new PreferansGameEngine.PreferansPlayer("P2"),
                new PreferansGameEngine.PreferansPlayer("P3")
        );
        PreferansGameEngine engine = new PreferansGameEngine(deck, players);

        Hand sampleHand = new Hand();
        Card sevenSpades = new Card(Rank.SEVEN, Suit.SPADES);
        Card aceHearts = new Card(Rank.ACE, Suit.HEARTS);
        sampleHand.addCards(List.of(sevenSpades, aceHearts));

        assertFalse(engine.isValidPlay(sampleHand, aceHearts, Suit.DIAMONDS, Suit.SPADES));
        assertTrue(engine.isValidPlay(sampleHand, sevenSpades, Suit.DIAMONDS, Suit.SPADES));
    }

    @Test
    @DisplayName("Widow discard is atomic and scoring requires all 10 completed tricks")
    void testAtomicWidowAndFullDealScoring() {
        Deck deck = Deck.createPreferans32Deck();
        deck.shuffle(new Random(7L));
        PreferansGameEngine.PreferansPlayer p1 = new PreferansGameEngine.PreferansPlayer("P1");
        PreferansGameEngine.PreferansPlayer p2 = new PreferansGameEngine.PreferansPlayer("P2");
        PreferansGameEngine.PreferansPlayer p3 = new PreferansGameEngine.PreferansPlayer("P3");
        List<PreferansGameEngine.PreferansPlayer> players = List.of(p1, p2, p3);

        PreferansGameEngine engine = new PreferansGameEngine(deck, players);
        engine.submitBid(0, PreferansContract.SIX_SPADES);
        engine.submitBid(1, PreferansContract.SEVEN_DIAMONDS);
        assertEquals(1, engine.getDeclarerIndex());

        // Attempt invalid discard using a card held by another player -> state must remain intact
        Card opponentCard = p1.getHand().getCards().get(0);
        Card validCard = p2.getHand().getCards().get(0);
        assertThrows(GameStateException.class, () -> engine.claimWidowAndDiscard(validCard, opponentCard));
        assertEquals(10, p2.getHand().size());
        assertEquals(2, engine.getWidow().size());

        // Valid widow discard
        List<Card> p2Cards = p2.getHand().getCards();
        engine.claimWidowAndDiscard(p2Cards.get(0), p2Cards.get(1));
        assertEquals(10, p2.getHand().size());
        assertTrue(engine.getWidow().isEmpty());

        // Premature scoring must fail
        assertThrows(GameStateException.class, engine::scoreDeal);

        // Play all 10 legal tricks
        int leader = 0;
        Suit trump = PreferansContract.SEVEN_DIAMONDS.getTrumpSuit();
        for (int t = 0; t < 10; t++) {
            Card[] played = new Card[3];
            Suit ledSuit = null;
            for (int offset = 0; offset < 3; offset++) {
                Hand h = players.get((leader + offset) % 3).getHand();
                final Suit currentLed = ledSuit;
                Card legal = h.getCards().stream()
                        .filter(c -> engine.isValidPlay(h, c, currentLed, trump))
                        .findFirst()
                        .orElseThrow();
                played[offset] = legal;
                if (offset == 0) {
                    ledSuit = legal.suit();
                }
            }
            leader = engine.playTrick(leader, played[0], played[1], played[2]);
        }

        assertEquals(10, engine.getTricksPlayed());
        assertEquals(10, p1.getTricksWon() + p2.getTricksWon() + p3.getTricksWon());

        engine.scoreDeal();
        assertTrue(p2.getPoolPoints() > 0 || p2.getMountainPoints() > 0);
        assertThrows(GameStateException.class, engine::scoreDeal);
    }
}