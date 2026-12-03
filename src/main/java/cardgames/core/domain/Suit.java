package cardgames.core.domain;

/**
 * Represents the four standard playing card suits, including color
 * classification for Solitaire and suit hierarchy for Preferans.
 */
public enum Suit {
    SPADES("♠", Color.BLACK, 1),
    CLUBS("♣", Color.BLACK, 2),
    DIAMONDS("♦", Color.RED, 3),
    HEARTS("♥", Color.RED, 4);

    public enum Color {
        RED, BLACK
    }

    private final String symbol;
    private final Color color;
    private final int preferansOrder;

    Suit(String symbol, Color color, int preferansOrder) {
        this.symbol = symbol;
        this.color = color;
        this.preferansOrder = preferansOrder;
    }

    public String getSymbol() {
        return symbol;
    }

    public Color getColor() {
        return color;
    }

    public int getPreferansOrder() {
        return preferansOrder;
    }

    public boolean isOppositeColor(Suit other) {
        return this.color != other.color;
    }
}
