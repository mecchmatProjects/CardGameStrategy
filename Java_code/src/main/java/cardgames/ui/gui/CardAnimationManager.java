package cardgames.ui.gui;

import cardgames.core.domain.Card;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.Graphics2D;
import java.awt.Point;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * Drives 60 FPS cubic ease-out card-sliding animations on a Swing component.
 * All operations execute on the Swing Event Dispatch Thread (EDT).
 */
public class CardAnimationManager {

    private static final int FRAME_DELAY_MS = 16;

    /**
     * Specification for a single animated card flight.
     *
     * @param card     card being moved
     * @param faceDown true to render the card back during flight
     * @param from     starting top-left coordinate
     * @param to       destination top-left coordinate
     * @param delayMs  stagger delay before this card begins moving
     */
    public record FlightSpec(Card card, boolean faceDown, Point from, Point to, int delayMs) {
        public FlightSpec {
            Objects.requireNonNull(card, "Card cannot be null");
            Objects.requireNonNull(from, "Start point cannot be null");
            Objects.requireNonNull(to, "Destination point cannot be null");
        }
    }

    private static final class ActiveFlight {
        final FlightSpec spec;
        final long startTimeMs;
        final int durationMs;

        ActiveFlight(FlightSpec spec, long startTimeMs, int durationMs) {
            this.spec = spec;
            this.startTimeMs = startTimeMs;
            this.durationMs = Math.max(1, durationMs);
        }
    }

    private final JComponent target;
    private final List<ActiveFlight> activeFlights = new ArrayList<>();
    private final Timer frameTimer;

    /**
     * Creates an animation manager bound to the given Swing painting surface.
     *
     * @param target component repainted on every animation frame
     */
    public CardAnimationManager(JComponent target) {
        this.target = Objects.requireNonNull(target, "Target component cannot be null");
        this.frameTimer = new Timer(FRAME_DELAY_MS, e -> onTick());
    }

    /**
     * Starts a single card-sliding animation.
     *
     * @param card       card to animate
     * @param faceDown   true to draw the card back in flight
     * @param from       origin point
     * @param to         destination point
     * @param durationMs flight duration in milliseconds
     */
    public void animateCard(Card card, boolean faceDown, Point from, Point to, int durationMs) {
        animateBatch(List.of(new FlightSpec(card, faceDown, from, to, 0)), durationMs);
    }

    /**
     * Starts one or more parallel or staggered card flights.
     *
     * @param specs      list of card flights
     * @param durationMs duration of each flight in milliseconds
     */
    public void animateBatch(List<FlightSpec> specs, int durationMs) {
        if (specs == null || specs.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (FlightSpec spec : specs) {
            activeFlights.add(new ActiveFlight(spec, now + Math.max(0, spec.delayMs()), durationMs));
        }
        if (!frameTimer.isRunning()) {
            frameTimer.start();
        }
        target.repaint();
    }

    /**
     * Checks whether the specified card is currently animating so its destination
     * slot can suppress static drawing until it lands.
     *
     * @param card card to check
     * @return true if currently airborne or queued for flight
     */
    public boolean isCardInFlight(Card card) {
        if (card == null || activeFlights.isEmpty()) {
            return false;
        }
        for (ActiveFlight flight : activeFlights) {
            if (flight.spec.card().equals(card)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return true if any card animation is still running
     */
    public boolean isAnimating() {
        return !activeFlights.isEmpty();
    }

    /**
     * Immediately stops and clears all active animations.
     */
    public void cancelAll() {
        activeFlights.clear();
        frameTimer.stop();
        target.repaint();
    }

    /**
     * Renders all currently airborne cards on top of the table canvas.
     *
     * @param g Graphics2D context from paintComponent
     */
    public void drawActive(Graphics2D g) {
        if (activeFlights.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (ActiveFlight flight : activeFlights) {
            if (now < flight.startTimeMs) {
                continue;
            }
            double t = Math.min(1.0, (double) (now - flight.startTimeMs) / flight.durationMs);
            double eased = 1.0 - Math.pow(1.0 - t, 3);
            int x = (int) Math.round(flight.spec.from().x + (flight.spec.to().x - flight.spec.from().x) * eased);
            int y = (int) Math.round(flight.spec.from().y + (flight.spec.to().y - flight.spec.from().y) * eased);

            if (flight.spec.faceDown()) {
                CardRenderer.drawCardBack(g, x, y);
            } else {
                CardRenderer.drawCard(g, flight.spec.card(), x, y, false, false);
            }
        }
    }

    private void onTick() {
        long now = System.currentTimeMillis();
        Iterator<ActiveFlight> it = activeFlights.iterator();
        while (it.hasNext()) {
            ActiveFlight flight = it.next();
            if (now >= flight.startTimeMs + flight.durationMs) {
                it.remove();
            }
        }
        if (activeFlights.isEmpty()) {
            frameTimer.stop();
        }
        target.repaint();
    }
}