package cardgames.poker;

import cardgames.core.domain.Card;
import cardgames.core.domain.Rank;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PokerHandEvaluatorTest {

    private final PokerHandEvaluator evaluator = new PokerHandEvaluator();

    @Test
    @DisplayName("Evaluator distinguishes Royal Flush and Full House accurately")
    void testHighTierHands() {
        List<Card> royalFlush = List.of(
                new Card(Rank.ACE, Suit.SPADES),
                new Card(Rank.KING, Suit.SPADES),
                new Card(Rank.QUEEN, Suit.SPADES),
                new Card(Rank.JACK, Suit.SPADES),
                new Card(Rank.TEN, Suit.SPADES)
        );
        EvaluatedHand rfEval = evaluator.evaluateFiveCardHand(royalFlush);
        assertEquals(HandCategory.ROYAL_FLUSH, rfEval.category());

        List<Card> fullHouse = List.of(
                new Card(Rank.KING, Suit.HEARTS),
                new Card(Rank.KING, Suit.DIAMONDS),
                new Card(Rank.KING, Suit.CLUBS),
                new Card(Rank.TEN, Suit.SPADES),
                new Card(Rank.TEN, Suit.HEARTS)
        );
        EvaluatedHand fhEval = evaluator.evaluateFiveCardHand(fullHouse);
        assertEquals(HandCategory.FULL_HOUSE, fhEval.category());
        assertTrue(rfEval.compareTo(fhEval) > 0);
    }

    @Test
    @DisplayName("Evaluator handles Ace-low Wheel Straight and rejects duplicate cards")
    void testWheelStraightAndDuplicateValidation() {
        List<Card> sevenCardPool = List.of(
                new Card(Rank.ACE, Suit.HEARTS),
                new Card(Rank.TWO, Suit.CLUBS),
                new Card(Rank.THREE, Suit.DIAMONDS),
                new Card(Rank.FOUR, Suit.SPADES),
                new Card(Rank.FIVE, Suit.HEARTS),
                new Card(Rank.NINE, Suit.CLUBS),
                new Card(Rank.KING, Suit.DIAMONDS)
        );

        EvaluatedHand best = evaluator.evaluateBestHand(sevenCardPool);
        assertEquals(HandCategory.STRAIGHT, best.category());
        assertEquals(5, best.tieBreakers().get(0));

        List<Card> duplicateHand = List.of(
                new Card(Rank.ACE, Suit.SPADES),
                new Card(Rank.ACE, Suit.SPADES),
                new Card(Rank.KING, Suit.HEARTS),
                new Card(Rank.QUEEN, Suit.CLUBS),
                new Card(Rank.JACK, Suit.DIAMONDS)
        );
        assertThrows(GameStateException.class, () -> evaluator.evaluateFiveCardHand(duplicateHand));
    }
}