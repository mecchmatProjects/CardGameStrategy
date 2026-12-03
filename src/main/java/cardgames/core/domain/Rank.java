package cardgames.core.domain;

/**
 * Represents standard playing card ranks from Two (2) to Ace (14).
 */
public enum Rank {
    TWO(2, "2"),
    THREE(3, "3"),
    FOUR(4, "4"),
    FIVE(5, "5"),
    SIX(6, "6"),
    SEVEN(7, "7"),
    EIGHT(8, "8"),
    NINE(9, "9"),
    TEN(10, "10"),
    JACK(11, "J"),
    QUEEN(12, "Q"),
    KING(13, "K"),
    ACE(14, "A");

    private final int numericValue;
    private final String label;

    Rank(int numericValue, String label) {
        this.numericValue = numericValue;
        this.label = label;
    }

    /**
     * @return High-Ace numeric weight (2 through 14).
     */
    public int getNumericValue() {
        return numericValue;
    }

    /**
     * @return Low-Ace numeric weight used in Solitaire foundations (Ace = 1).
     */
    public int getSolitaireValue() {
        return this == ACE ? 1 : numericValue;
    }

    /**
     * @return Display symbol for the rank.
     */
    public String getLabel() {
        return label;
    }
}
