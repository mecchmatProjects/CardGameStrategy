package cardgames.poker;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Rank;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class PokerAnalyticsAndGameTest {

    @Test
    @DisplayName("TexasHoldemEngine validates players, progresses streets, and prevents double showdown")
    void testTexasHoldemFlowAndGuards() {
        Deck deck = Deck.createStandard52Deck();
        deck.shuffle(new Random(99L));

        TexasHoldemEngine.PokerPlayer p1 = new TexasHoldemEngine.PokerPlayer("Alice", 1000);
        TexasHoldemEngine.PokerPlayer p2 = new TexasHoldemEngine.PokerPlayer("Bob", 1000);

        assertThrows(GameStateException.class, () ->
                new TexasHoldemEngine(Deck.createStandard52Deck(), List.of(
                        new TexasHoldemEngine.PokerPlayer("Dup", 100),
                        new TexasHoldemEngine.PokerPlayer("Dup", 100)
                )));

        TexasHoldemEngine engine = new TexasHoldemEngine(deck, List.of(p1, p2));
        assertEquals(TexasHoldemEngine.Stage.PRE_FLOP, engine.getCurrentStage());

        engine.placeBet("Alice", 100);
        engine.placeBet("Bob", 100);
        assertEquals(200, engine.getPot());

        engine.advanceStage();
        assertEquals(3, engine.getCommunityCards().size());
        engine.advanceStage();
        engine.advanceStage();
        assertEquals(5, engine.getCommunityCards().size());

        List<TexasHoldemEngine.PokerPlayer> winners = engine.resolveShowdown();
        assertFalse(winners.isEmpty());
        assertEquals(0, engine.getPot());
        assertEquals(2000, p1.getChips() + p2.getChips());
        assertThrows(GameStateException.class, engine::resolveShowdown);
    }

    @Test
    @DisplayName("PokerAnalyticsEngine computes pot odds, Pocket Aces equity, and rejects card overlap")
    void testPokerAnalytics() {
        PokerAnalyticsEngine analytics = new PokerAnalyticsEngine();
        assertEquals(0.25, analytics.calculatePotOdds(150.0, 50.0), 1e-6);
        assertTrue(analytics.calculateExpectedValue(0.50, 150.0, 50.0) > 0.0);

        Card aceSpades = new Card(Rank.ACE, Suit.SPADES);
        Card aceHearts = new Card(Rank.ACE, Suit.HEARTS);
        double equity = analytics.calculateMonteCarloEquity(List.of(aceSpades, aceHearts), List.of(), 1, 500, 42L);
        assertTrue(equity > 0.75, "Pocket Aces heads-up pre-flop equity should exceed 75%");

        assertThrows(GameStateException.class, () ->
                analytics.calculateMonteCarloEquity(List.of(aceSpades, aceHearts), List.of(aceSpades), 1, 100, 42L));
    }
}