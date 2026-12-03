package cardgames.solitaire;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.GameFamily;
import cardgames.core.domain.GameMetrics;
import cardgames.core.domain.Rank;
import cardgames.core.domain.Suit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KlondikeSolitaireTest {

    @Test
    @DisplayName("Klondike deals 28 tableau cards, 24 stock cards, and exposes read-only piles")
    void testKlondikeSetupAndEncapsulation() {
        Deck deck = Deck.createStandard52Deck();
        KlondikeGame game = new KlondikeGame(deck);

        assertEquals(7, game.getTableau().size());
        assertEquals(24, game.getStockSize());
        assertTrue(game.isWasteEmpty());
        assertTrue(game.peekWaste().isEmpty());

        assertThrows(UnsupportedOperationException.class, () -> game.getTableau().clear());
        assertThrows(UnsupportedOperationException.class, () -> game.getTableau().get(0).getFaceUp().clear());

        assertTrue(game.canMoveToFoundation(new Card(Rank.ACE, Suit.SPADES)));
        assertFalse(game.canMoveToFoundation(new Card(Rank.TWO, Suit.SPADES)));

        game.drawFromStock();
        assertEquals(23, game.getStockSize());
        assertEquals(1, game.getWasteSize());
        assertTrue(game.peekWaste().isPresent());
        assertTrue(game.countAvailableLegalMoves() >= 1);
    }

    @Test
    @DisplayName("SolitaireAnalyzer computes valid efficiency and simulation metrics")
    void testSolitaireAnalyzer() {
        SolitaireAnalyzer analyzer = new SolitaireAnalyzer();
        GameMetrics metrics = analyzer.runSimulationAnalysis(25, 12345L);
        
        assertTrue(metrics.averageBranchingFactor() > 0.0);
        assertTrue(metrics.informationVisibility() > 0.0 && metrics.informationVisibility() <= 1.0);
        assertTrue(metrics.domainSpecificMetrics().containsKey("MoveEfficiencyRatio"));
    }
}
