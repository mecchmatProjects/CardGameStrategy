package cardgames.poker;

/**
 * Standard 5-card Poker hand rankings ordered from lowest (High Card) to highest (Royal Flush).
 */
public enum HandCategory {
    HIGH_CARD(1, "High Card"),
    ONE_PAIR(2, "One Pair"),
    TWO_PAIR(3, "Two Pair"),
    THREE_OF_A_KIND(4, "Three of a Kind"),
    STRAIGHT(5, "Straight"),
    FLUSH(6, "Flush"),
    FULL_HOUSE(7, "Full House"),
    FOUR_OF_A_KIND(8, "Four of a Kind"),
    STRAIGHT_FLUSH(9, "Straight Flush"),
    ROYAL_FLUSH(10, "Royal Flush");

    private final int strength;
    private final String label;

    HandCategory(int strength, String label) {
        this.strength = strength;
        this.label = label;
    }

    public int getStrength() {
        return strength;
    }

    public String getLabel() {
        return label;
    }
}