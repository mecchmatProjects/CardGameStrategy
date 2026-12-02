package cardgames.core.domain;

public enum GameFamily {
    SOLITAIRE("Klondike Solitaire (Patience)"),
    POKER("Texas Hold'em Poker"),
    PREFERANS("Preferans");

    private final String displayName;

    GameFamily(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
