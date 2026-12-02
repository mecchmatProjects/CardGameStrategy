package cardgames.core.domain;

public interface Player {

    /**
     * @return unique identifier or display name of the player
     */
    String getId();

    /**
     * @return the player's current hand of cards
     */
    Hand getHand();
}
