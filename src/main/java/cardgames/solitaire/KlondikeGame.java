package cardgames.solitaire;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Rank;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementation of Klondike Solitaire (Patience) rules including
 * 7 Tableau piles, 4 Suit Foundations, Stock pile, and Waste pile.
 */
public class KlondikeGame {

    /**
     * Represents a single column in the 7-column Klondike tableau.
     * Mutators are package-private to prevent external callers from bypassing game rules.
     */
    public static class TableauPile {
        private final Deque<Card> faceDown = new ArrayDeque<>();
        private final List<Card> faceUp = new ArrayList<>();

        void addFaceDown(Card card) {
            faceDown.addLast(card);
        }

        void addFaceUp(Card card) {
            faceUp.add(card);
        }

        Card removeTopFaceUp() {
            if (faceUp.isEmpty()) {
                throw new GameStateException("Tableau pile has no face-up cards.");
            }
            return faceUp.remove(faceUp.size() - 1);
        }

        List<Card> removeSubstack(int count) {
            if (count <= 0 || count > faceUp.size()) {
                throw new GameStateException("Invalid substack count: " + count);
            }
            int startIndex = faceUp.size() - count;
            List<Card> movingCards = new ArrayList<>(faceUp.subList(startIndex, faceUp.size()));
            faceUp.subList(startIndex, faceUp.size()).clear();
            return movingCards;
        }

        void flipTopIfNeeded() {
            if (faceUp.isEmpty() && !faceDown.isEmpty()) {
                faceUp.add(faceDown.removeLast());
            }
        }

        /**
         * @return unmodifiable view of face-up cards from bottom to top
         */
        public List<Card> getFaceUp() {
            return Collections.unmodifiableList(faceUp);
        }

        /**
         * @return number of face-down cards remaining in this column
         */
        public int getFaceDownCount() {
            return faceDown.size();
        }

        /**
         * @return true if no face-down or face-up cards remain
         */
        public boolean isEmpty() {
            return faceDown.isEmpty() && faceUp.isEmpty();
        }

        /**
         * @return the exposed top card of this tableau column
         * @throws GameStateException if the pile has no face-up cards
         */
        public Card topCard() {
            if (faceUp.isEmpty()) {
                throw new GameStateException("Tableau pile has no face-up cards.");
            }
            return faceUp.get(faceUp.size() - 1);
        }
    }

    private final Deque<Card> stock = new ArrayDeque<>();
    private final Deque<Card> waste = new ArrayDeque<>();
    private final Map<Suit, Deque<Card>> foundations = new EnumMap<>(Suit.class);
    private final List<TableauPile> tableau = new ArrayList<>(7);

    private int totalMoves = 0;
    private int productiveMoves = 0;
    private int maxMoveDepth = 0;

    /**
     * Initializes a new Klondike game from the provided 52-card deck.
     *
     * @param deck a full 52-card Deck
     */
    public KlondikeGame(Deck deck) {
        Objects.requireNonNull(deck, "Deck must not be null");
        if (deck.size() != 52) {
            throw new GameStateException("Klondike requires a full 52-card deck.");
        }
        for (Suit suit : Suit.values()) {
            foundations.put(suit, new ArrayDeque<>());
        }
        for (int col = 0; col < 7; col++) {
            TableauPile pile = new TableauPile();
            for (int row = 0; row < col; row++) {
                pile.addFaceDown(deck.draw());
            }
            pile.addFaceUp(deck.draw());
            tableau.add(pile);
        }
        while (!deck.isEmpty()) {
            stock.addLast(deck.draw());
        }
    }

    /**
     * Draws one card from Stock to Waste, or recycles Waste back into Stock if Stock is empty.
     */
    public void drawFromStock() {
        if (stock.isEmpty() && waste.isEmpty()) {
            throw new GameStateException("Both stock and waste piles are empty.");
        }
        totalMoves++;
        if (!stock.isEmpty()) {
            waste.addLast(stock.removeFirst());
        } else {
            while (!waste.isEmpty()) {
                stock.addLast(waste.removeFirst());
            }
        }
    }

    /**
     * Checks if a candidate card can be legally placed onto a foundation pile.
     *
     * @param card candidate card
     * @return true if legal
     */
    public boolean canMoveToFoundation(Card card) {
        Objects.requireNonNull(card, "Card cannot be null");
        Deque<Card> pile = foundations.get(card.suit());
        if (pile.isEmpty()) {
            return card.rank() == Rank.ACE;
        }
        return card.rank().getSolitaireValue() == pile.peekLast().rank().getSolitaireValue() + 1;
    }

    /**
     * Checks if a candidate card can be legally placed onto a target tableau column
     * (Kings on empty columns; alternating color and descending rank otherwise).
     *
     * @param card      card to move
     * @param targetCol index [0..6] of the destination column
     * @return true if legal
     */
    public boolean canMoveToTableau(Card card, int targetCol) {
        Objects.requireNonNull(card, "Card cannot be null");
        validateColumnIndex(targetCol);
        TableauPile destination = tableau.get(targetCol);
        if (destination.isEmpty()) {
            return card.rank() == Rank.KING;
        }
        Card targetTop = destination.topCard();
        return card.suit().isOppositeColor(targetTop.suit())
                && card.rank().getSolitaireValue() == targetTop.rank().getSolitaireValue() - 1;
    }

    /**
     * Moves the top card of the Waste pile to its corresponding Suit Foundation.
     */
    public void moveWasteToFoundation() {
        if (waste.isEmpty()) {
            throw new GameStateException("Waste pile is empty.");
        }
        Card top = waste.peekLast();
        if (!canMoveToFoundation(top)) {
            throw new GameStateException("Cannot move " + top + " to foundation.");
        }
        foundations.get(top.suit()).addLast(waste.removeLast());
        recordProductiveMove();
    }

    /**
     * Moves the top card of the Waste pile to a target Tableau column.
     *
     * @param targetCol destination column index [0..6]
     */
    public void moveWasteToTableau(int targetCol) {
        if (waste.isEmpty()) {
            throw new GameStateException("Waste pile is empty.");
        }
        Card top = waste.peekLast();
        if (!canMoveToTableau(top, targetCol)) {
            throw new GameStateException("Illegal tableau move for " + top + " to column " + targetCol);
        }
        tableau.get(targetCol).addFaceUp(waste.removeLast());
        recordProductiveMove();
    }

    /**
     * Moves the top card of a Tableau column to its Suit Foundation.
     *
     * @param sourceCol origin column index [0..6]
     */
    public void moveTableauToFoundation(int sourceCol) {
        validateColumnIndex(sourceCol);
        TableauPile source = tableau.get(sourceCol);
        if (source.isEmpty()) {
            throw new GameStateException("Source tableau column " + sourceCol + " is empty.");
        }
        Card top = source.topCard();
        if (!canMoveToFoundation(top)) {
            throw new GameStateException("Cannot move " + top + " to foundation.");
        }
        source.removeTopFaceUp();
        source.flipTopIfNeeded();
        foundations.get(top.suit()).addLast(top);
        recordProductiveMove();
    }

    /**
     * Moves a substack of face-up cards from one Tableau column to another.
     *
     * @param sourceCol origin column index [0..6]
     * @param count     number of face-up cards to transfer
     * @param targetCol destination column index [0..6]
     */
    public void moveTableauToTableau(int sourceCol, int count, int targetCol) {
        validateColumnIndex(sourceCol);
        validateColumnIndex(targetCol);
        if (sourceCol == targetCol) {
            throw new GameStateException("Source and target columns must be distinct.");
        }
        TableauPile source = tableau.get(sourceCol);
        List<Card> faceUp = source.getFaceUp();
        if (count <= 0 || count > faceUp.size()) {
            throw new GameStateException("Invalid substack count: " + count);
        }
        Card leadingCard = faceUp.get(faceUp.size() - count);
        if (!canMoveToTableau(leadingCard, targetCol)) {
            throw new GameStateException("Cannot move substack led by " + leadingCard + " to column " + targetCol);
        }
        List<Card> movingCards = source.removeSubstack(count);
        source.flipTopIfNeeded();
        movingCards.forEach(tableau.get(targetCol)::addFaceUp);
        recordProductiveMove();
    }

    /**
     * Counts all currently available legal moves across Waste, Tableau, and Stock.
     *
     * @return number of legal actions available in the current state
     */
    public int countAvailableLegalMoves() {
        int legalMoves = 0;
        if (!stock.isEmpty() || !waste.isEmpty()) {
            legalMoves++;
        }
        if (!waste.isEmpty()) {
            Card wasteTop = waste.peekLast();
            if (canMoveToFoundation(wasteTop)) {
                legalMoves++;
            }
            for (int col = 0; col < 7; col++) {
                if (canMoveToTableau(wasteTop, col)) {
                    legalMoves++;
                }
            }
        }
        for (int src = 0; src < 7; src++) {
            TableauPile pile = tableau.get(src);
            if (!pile.isEmpty()) {
                if (canMoveToFoundation(pile.topCard())) {
                    legalMoves++;
                }
                List<Card> faceUp = pile.getFaceUp();
                for (Card leading : faceUp) {
                    for (int dst = 0; dst < 7; dst++) {
                        if (src != dst && canMoveToTableau(leading, dst)) {
                            legalMoves++;
                        }
                    }
                }
            }
        }
        return legalMoves;
    }

    /**
     * @return number of cards currently face-up across tableau, foundations, and waste
     */
    public int getVisibleCardCount() {
        int tableauFaceUp = tableau.stream().mapToInt(p -> p.getFaceUp().size()).sum();
        return tableauFaceUp + getFoundationCardCount() + waste.size();
    }

    private void recordProductiveMove() {
        totalMoves++;
        productiveMoves++;
        maxMoveDepth = Math.max(maxMoveDepth, totalMoves);
    }

    private void validateColumnIndex(int col) {
        if (col < 0 || col >= 7) {
            throw new GameStateException("Tableau column index must be between 0 and 6.");
        }
    }

    /**
     * @return true if all 52 cards have been moved to the 4 foundation piles
     */
    public boolean isGameWon() {
        return getFoundationCardCount() == 52;
    }

    /**
     * @return total number of cards across all 4 suit foundations
     */
    public int getFoundationCardCount() {
        return foundations.values().stream().mapToInt(Deque::size).sum();
    }

    /**
     * @return ratio of state-advancing moves to total moves (including stock cycles)
     */
    public double getMoveEfficiency() {
        return totalMoves == 0 ? 0.0 : (double) productiveMoves / totalMoves;
    }

    public int getTotalMoves() {
        return totalMoves;
    }

    public int getProductiveMoves() {
        return productiveMoves;
    }

    public int getMaxMoveDepth() {
        return maxMoveDepth;
    }

    /**
     * @return unmodifiable list of the 7 tableau columns
     */
    public List<TableauPile> getTableau() {
        return Collections.unmodifiableList(tableau);
    }

    /**
     * @return top card of the waste pile, if present
     */
    public Optional<Card> peekWaste() {
        return Optional.ofNullable(waste.peekLast());
    }

    public int getWasteSize() {
        return waste.size();
    }

    public int getStockSize() {
        return stock.size();
    }

    public boolean isWasteEmpty() {
        return waste.isEmpty();
    }

    public boolean isStockEmpty() {
        return stock.isEmpty();
    }
}
