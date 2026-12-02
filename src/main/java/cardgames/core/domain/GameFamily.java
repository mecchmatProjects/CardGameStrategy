package cardgames.core.domain;

public enum GameFamily {
    SOLITAIRE("Solitaire (Patience)"),
    POKER("Poker"),
    PREFERANS("Preferans");

    private final String displayName;

    GameFamily(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
