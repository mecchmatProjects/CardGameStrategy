package cardgames.core.exception;

/**
 * Domain exception thrown when an illegal move, invalid deck state,
 * or out-of-order phase transition is attempted.
 */
public class GameStateException extends RuntimeException {

    /**
     * Constructs a new GameStateException with a detail message.
     *
     * @param message explanation of the rule or state violation
     */
    public GameStateException(String message) {
        super(message);
    }
}
