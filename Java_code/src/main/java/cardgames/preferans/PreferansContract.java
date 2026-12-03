package cardgames.preferans;

import cardgames.core.domain.Suit;

/**
 * Standard contracts in Classic Preferans (6-level through 10-level suit/no-trump
 * contracts, plus Misere where the declarer must take 0 tricks).
 */
public enum PreferansContract {
    SIX_SPADES(6, Suit.SPADES, 2),
    SIX_CLUBS(6, Suit.CLUBS, 2),
    SIX_DIAMONDS(6, Suit.DIAMONDS, 2),
    SIX_HEARTS(6, Suit.HEARTS, 2),
    SIX_NO_TRUMP(6, null, 2),

    SEVEN_SPADES(7, Suit.SPADES, 4),
    SEVEN_CLUBS(7, Suit.CLUBS, 4),
    SEVEN_DIAMONDS(7, Suit.DIAMONDS, 4),
    SEVEN_HEARTS(7, Suit.HEARTS, 4),
    SEVEN_NO_TRUMP(7, null, 4),

    EIGHT_SPADES(8, Suit.SPADES, 6),
    EIGHT_CLUBS(8, Suit.CLUBS, 6),
    EIGHT_DIAMONDS(8, Suit.DIAMONDS, 6),
    EIGHT_HEARTS(8, Suit.HEARTS, 6),
    EIGHT_NO_TRUMP(8, null, 6),

    MISERE(0, null, 10),

    NINE_SPADES(9, Suit.SPADES, 8),
    NINE_CLUBS(9, Suit.CLUBS, 8),
    NINE_DIAMONDS(9, Suit.DIAMONDS, 8),
    NINE_HEARTS(9, Suit.HEARTS, 8),
    NINE_NO_TRUMP(9, null, 8),

    TEN_SPADES(10, Suit.SPADES, 10),
    TEN_CLUBS(10, Suit.CLUBS, 10),
    TEN_DIAMONDS(10, Suit.DIAMONDS, 10),
    TEN_HEARTS(10, Suit.HEARTS, 10),
    TEN_NO_TRUMP(10, null, 10);

    private final int requiredTricks;
    private final Suit trumpSuit;
    private final int basePoolValue;

    PreferansContract(int requiredTricks, Suit trumpSuit, int basePoolValue) {
        this.requiredTricks = requiredTricks;
        this.trumpSuit = trumpSuit;
        this.basePoolValue = basePoolValue;
    }

    /**
     * @return number of tricks required by declarer (0 for MISERE)
     */
    public int getRequiredTricks() {
        return requiredTricks;
    }

    /**
     * @return trump suit, or null for No-Trump and Misere contracts
     */
    public Suit getTrumpSuit() {
        return trumpSuit;
    }

    /**
     * @return base contract value in Pool (Bullet) points and per-undertrick Mountain penalty
     */
    public int getBasePoolValue() {
        return basePoolValue;
    }

    public boolean isMisere() {
        return this == MISERE;
    }
}