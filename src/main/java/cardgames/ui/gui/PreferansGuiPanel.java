package cardgames.ui.gui;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Hand;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;
import cardgames.preferans.PreferansContract;
import cardgames.preferans.PreferansGameEngine;
import cardgames.preferans.PreferansGameEngine.PreferansPlayer;
import cardgames.ui.gui.CardAnimationManager.FlightSpec;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Graphical 3-player Classic Preferans view supporting contract bidding,
 * visual widow discard, staggered trick-card sliding animations,
 * multi-deal auto-simulation, and skip-to-results.
 */
public class PreferansGuiPanel extends JPanel {

    private static final PreferansContract[] CONTRACTS = {
            PreferansContract.SIX_SPADES, PreferansContract.SIX_CLUBS,
            PreferansContract.SIX_DIAMONDS, PreferansContract.SIX_HEARTS,
            PreferansContract.SIX_NO_TRUMP, PreferansContract.SEVEN_SPADES,
            PreferansContract.MISERE
    };

    private final Random random = new Random();
    private final JComboBox<PreferansContract> contractBox = new JComboBox<>(CONTRACTS);
    private final JButton bidButton = new JButton("Confirm Bid");
    private final JButton autoDealButton = new JButton("Run Auto-Sim");
    private final JSpinner dealsSpinner = new JSpinner(new SpinnerNumberModel(20, 1, 1000, 5));
    private final JLabel statusLabel = new JLabel("Choose a contract or run a simulation.");
    private final Timer autoTimer;
    private final Timer trickPauseTimer;
    private final PreferansCanvas canvas;
    private final CardAnimationManager animManager;

    private PreferansGameEngine engine;
    private List<PreferansPlayer> players;
    private final List<Card> discardSelection = new ArrayList<>();
    private List<Card> twelveCardPool = new ArrayList<>();
    private boolean awaitingDiscard = false;
    private boolean trickPauseActive = false;
    private boolean currentDealRecorded = false;

    private int trickLeader = 0;
    private int currentOffset = 0;
    private Suit currentLedSuit = null;
    private final Card[] pendingPlayed = new Card[3];
    private final Card[] tableCards = new Card[3];
    private String trickBanner = "Bidding Phase";

    private int completedDeals = 0;
    private int fulfilledContracts = 0;
    private int totalDeclarerTricks = 0;
    private int totalPoolPoints = 0;
    private int totalMountainPoints = 0;

    public PreferansGuiPanel() {
        super(new BorderLayout());
        this.canvas = new PreferansCanvas();
        this.animManager = new CardAnimationManager(canvas);
        this.autoTimer = new Timer(520, e -> performAutoStep());
        this.trickPauseTimer = new Timer(950, e -> finishTrickPause());
        this.trickPauseTimer.setRepeats(false);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton newDealBtn = new JButton("New Deal");
        JButton skipBtn = new JButton("Skip to Results");
        JSlider speedSlider = new JSlider(90, 950, 520);
        speedSlider.setInverted(true);
        speedSlider.setToolTipText("Simulation Speed");

        newDealBtn.addActionListener(e -> {
            resetBatchStats();
            startNewDeal();
        });
        bidButton.addActionListener(e -> confirmManualBid());
        autoDealButton.addActionListener(e -> toggleAutoDeal());
        skipBtn.addActionListener(e -> skipAllToResults());
        speedSlider.addChangeListener(e -> autoTimer.setDelay(speedSlider.getValue()));

        controls.add(newDealBtn);
        controls.add(new JLabel("Contract:"));
        controls.add(contractBox);
        controls.add(bidButton);
        controls.add(new JLabel("Deals:"));
        controls.add(dealsSpinner);
        controls.add(autoDealButton);
        controls.add(skipBtn);
        controls.add(new JLabel("Speed:"));
        controls.add(speedSlider);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT));
        footer.add(statusLabel);

        add(controls, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        startNewDeal();
    }

    private int currentAnimDurationMs() {
        return Math.min(220, Math.max(70, autoTimer.getDelay() / 2));
    }

    private void resetBatchStats() {
        completedDeals = 0;
        fulfilledContracts = 0;
        totalDeclarerTricks = 0;
        totalPoolPoints = 0;
        totalMountainPoints = 0;
    }

    private void startNewDeal() {
        stopTimers();
        animManager.cancelAll();
        dealFreshTable();
        trickBanner = "Bidding Phase — Select a contract or Run Auto-Sim";
        statusLabel.setText("10 cards dealt to each player + 2-card Widow.");
        canvas.repaint();
    }

    private void dealFreshTable() {
        Deck deck = Deck.createPreferans32Deck();
        deck.shuffle(random);
        players = List.of(
                new PreferansPlayer("You"),
                new PreferansPlayer("East Bot"),
                new PreferansPlayer("West Bot")
        );
        engine = new PreferansGameEngine(deck, players);
        players.get(0).getHand().sort();

        discardSelection.clear();
        twelveCardPool.clear();
        awaitingDiscard = false;
        trickPauseActive = false;
        currentDealRecorded = false;
        trickLeader = 0;
        currentOffset = 0;
        currentLedSuit = null;
        clearTableCards();

        bidButton.setEnabled(true);
        contractBox.setEnabled(true);
    }

    private void stopTimers() {
        autoTimer.stop();
        trickPauseTimer.stop();
        trickPauseActive = false;
        autoDealButton.setText("Run Auto-Sim");
    }

    private void toggleAutoDeal() {
        if (autoTimer.isRunning()) {
            stopTimers();
        } else {
            int target = (Integer) dealsSpinner.getValue();
            if (completedDeals >= target) {
                resetBatchStats();
                dealFreshTable();
            } else if (currentDealRecorded) {
                dealFreshTable();
            }
            trickPauseTimer.stop();
            trickPauseActive = false;
            autoDealButton.setText("Pause Auto-Sim");
            autoTimer.start();
        }
    }

    private void confirmManualBid() {
        if (engine.getHighestContract() != null) {
            return;
        }
        PreferansContract chosen = (PreferansContract) contractBox.getSelectedItem();
        engine.submitBid(0, chosen);
        bidButton.setEnabled(false);
        contractBox.setEnabled(false);

        twelveCardPool = new ArrayList<>(players.get(0).getHand().getCards());
        twelveCardPool.addAll(engine.getWidow());
        twelveCardPool.sort(Comparator.naturalOrder());
        discardSelection.clear();
        awaitingDiscard = true;

        trickBanner = "Contract: " + chosen + " | Widow Revealed — Click 2 cards to discard";
        statusLabel.setText("Click any 2 cards in your 12-card pool to discard.");
        canvas.repaint();
    }

    private void performAutoStep() {
        if (animManager.isAnimating()) {
            return;
        }
        int target = (Integer) dealsSpinner.getValue();
        if (currentDealRecorded) {
            if (completedDeals >= target) {
                stopTimers();
                showBatchSummary(target);
                return;
            }
            dealFreshTable();
            trickBanner = String.format("Deal %d/%d — Starting Bidding", completedDeals + 1, target);
            canvas.repaint();
            return;
        }

        if (engine.getHighestContract() == null) {
            PreferansContract chosen = (PreferansContract) contractBox.getSelectedItem();
            engine.submitBid(0, chosen);
            bidButton.setEnabled(false);
            contractBox.setEnabled(false);
            trickBanner = String.format("Deal %d/%d — Auto Bid: %s", completedDeals + 1, target, chosen);
            statusLabel.setText("Declarer won bid " + chosen + ".");
            canvas.repaint();
            return;
        }
        if (!engine.getWidow().isEmpty()) {
            autoDiscardWidow();
            trickBanner = String.format("Deal %d/%d — Widow exchanged. Trick 1/10.", completedDeals + 1, target);
            canvas.repaint();
            return;
        }

        playOneAutoTrick(true);
        if (engine.getTricksPlayed() == 10) {
            finalizeCurrentDeal();
            if (completedDeals >= target) {
                stopTimers();
                trickBanner = "BATCH COMPLETE — Final Pool / Mountain / Whist Scores";
                statusLabel.setText(String.format("Modeled %d deals (%d contracts fulfilled).", completedDeals, fulfilledContracts));
                canvas.repaint();
                showBatchSummary(target);
                return;
            }
            trickBanner = String.format("Deal %d/%d Complete — Preparing next deal...", completedDeals, target);
        } else {
            trickBanner = String.format("Deal %d/%d — Trick %d/10 won by %s",
                    completedDeals + 1, target, engine.getTricksPlayed(), players.get(trickLeader).getId());
        }
        canvas.repaint();
    }

    private void skipAllToResults() {
        stopTimers();
        animManager.cancelAll();
        int target = (Integer) dealsSpinner.getValue();
        if (completedDeals >= target) {
            resetBatchStats();
            dealFreshTable();
        }

        while (completedDeals < target) {
            if (currentDealRecorded) {
                dealFreshTable();
            }
            if (engine.getHighestContract() == null) {
                engine.submitBid(0, (PreferansContract) contractBox.getSelectedItem());
                bidButton.setEnabled(false);
                contractBox.setEnabled(false);
            }
            if (!engine.getWidow().isEmpty()) {
                autoDiscardWidow();
            }
            while (engine.getTricksPlayed() < 10) {
                playOneAutoTrick(false);
            }
            finalizeCurrentDeal();
        }

        trickBanner = "SKIPPED TO RESULTS — " + completedDeals + " Deals Modeled";
        statusLabel.setText(String.format("Modeled %d deals (%d contracts made).", completedDeals, fulfilledContracts));
        canvas.repaint();
        showBatchSummary(target);
    }

    private void autoDiscardWidow() {
        Suit trump = engine.getHighestContract().getTrumpSuit();
        List<Card> pool = new ArrayList<>(players.get(0).getHand().getCards());
        pool.addAll(engine.getWidow());
        pool.sort(Comparator
                .comparing((Card c) -> c.suit() == trump ? 1 : 0)
                .thenComparingInt(c -> c.rank().getNumericValue()));
        engine.claimWidowAndDiscard(pool.get(0), pool.get(1));
        players.get(0).getHand().sort();
        awaitingDiscard = false;
        discardSelection.clear();
    }

    private void playOneAutoTrick(boolean animate) {
        Suit trump = engine.getHighestContract().getTrumpSuit();
        if (currentOffset == 0) {
            clearTableCards();
            currentLedSuit = null;
        }
        List<FlightSpec> flights = new ArrayList<>(3);
        int stagger = Math.min(95, currentAnimDurationMs() / 2);
        int animIndex = 0;

        while (currentOffset < 3) {
            int pIdx = (trickLeader + currentOffset) % 3;
            Hand hand = players.get(pIdx).getHand();
            Card chosen = chooseHeuristicCard(hand, currentLedSuit, trump);
            pendingPlayed[currentOffset] = chosen;
            tableCards[pIdx] = chosen;
            if (animate && canvas.getWidth() > 0) {
                flights.add(new FlightSpec(chosen, false, getSeatOriginPoint(pIdx), getTrickSlotPoint(pIdx), animIndex * stagger));
                animIndex++;
            }
            if (currentOffset == 0) {
                currentLedSuit = chosen.suit();
            }
            currentOffset++;
        }

        trickLeader = engine.playTrick(trickLeader, pendingPlayed[0], pendingPlayed[1], pendingPlayed[2]);
        currentOffset = 0;
        currentLedSuit = null;

        if (animate && !flights.isEmpty()) {
            animManager.animateBatch(flights, currentAnimDurationMs());
        }
    }

    private void finalizeCurrentDeal() {
        if (currentDealRecorded) {
            return;
        }
        engine.scoreDeal();
        currentDealRecorded = true;
        completedDeals++;
        PreferansPlayer declarer = players.get(0);
        PreferansContract contract = engine.getHighestContract();
        int tricks = declarer.getTricksWon();
        totalDeclarerTricks += tricks;
        totalPoolPoints += declarer.getPoolPoints();
        totalMountainPoints += declarer.getMountainPoints();
        boolean made = contract.isMisere() ? (tricks == 0) : (tricks >= contract.getRequiredTricks());
        if (made) {
            fulfilledContracts++;
        }
    }

    private void showBatchSummary(int target) {
        double successRate = completedDeals == 0 ? 0.0 : (fulfilledContracts * 100.0) / completedDeals;
        double avgTricks = completedDeals == 0 ? 0.0 : (double) totalDeclarerTricks / completedDeals;
        String summary = String.format(Locale.US,
                "Classic Preferans Simulation Summary (%d/%d deals)\n\n"
                        + "Contract Tested       : %s\n"
                        + "Contracts Fulfilled   : %d (%.1f%%)\n"
                        + "Avg Declarer Tricks   : %.2f / 10\n"
                        + "Cumulative Pool Pts   : %d\n"
                        + "Cumulative Mountain   : %d",
                completedDeals, target, contractBox.getSelectedItem(),
                fulfilledContracts, successRate, avgTricks, totalPoolPoints, totalMountainPoints);
        JOptionPane.showMessageDialog(this, summary, "Preferans Batch Results", JOptionPane.INFORMATION_MESSAGE);
    }

    private void advanceBotsBeforeHuman() {
        if (engine.getTricksPlayed() >= 10) {
            return;
        }
        Suit trump = engine.getHighestContract().getTrumpSuit();
        List<FlightSpec> flights = new ArrayList<>(2);
        int idx = 0;
        while (currentOffset < 3 && (trickLeader + currentOffset) % 3 != 0) {
            int pIdx = (trickLeader + currentOffset) % 3;
            Hand hand = players.get(pIdx).getHand();
            Card botCard = chooseHeuristicCard(hand, currentLedSuit, trump);
            pendingPlayed[currentOffset] = botCard;
            tableCards[pIdx] = botCard;
            if (canvas.getWidth() > 0) {
                flights.add(new FlightSpec(botCard, false, getSeatOriginPoint(pIdx), getTrickSlotPoint(pIdx), idx * 110));
                idx++;
            }
            if (currentOffset == 0) {
                currentLedSuit = botCard.suit();
            }
            currentOffset++;
        }
        if (!flights.isEmpty()) {
            animManager.animateBatch(flights, 200);
        }
        trickBanner = "Trick " + (engine.getTricksPlayed() + 1) + "/10 — Your turn (green cards are legal)";
        canvas.repaint();
    }

    private void handleHumanCardPlay(Card candidate, Point startOrigin) {
        Suit trump = engine.getHighestContract().getTrumpSuit();
        Hand humanHand = players.get(0).getHand();
        if (!engine.isValidPlay(humanHand, candidate, currentLedSuit, trump)) {
            statusLabel.setText("Illegal card: follow led suit or play trump if void.");
            return;
        }
        List<FlightSpec> flights = new ArrayList<>(3);
        pendingPlayed[currentOffset] = candidate;
        tableCards[0] = candidate;
        flights.add(new FlightSpec(candidate, false, startOrigin, getTrickSlotPoint(0), 0));

        if (currentOffset == 0) {
            currentLedSuit = candidate.suit();
        }
        currentOffset++;

        int staggerIdx = 1;
        while (currentOffset < 3) {
            int pIdx = (trickLeader + currentOffset) % 3;
            Hand botHand = players.get(pIdx).getHand();
            Card botCard = chooseHeuristicCard(botHand, currentLedSuit, trump);
            pendingPlayed[currentOffset] = botCard;
            tableCards[pIdx] = botCard;
            flights.add(new FlightSpec(botCard, false, getSeatOriginPoint(pIdx), getTrickSlotPoint(pIdx), staggerIdx * 120));
            staggerIdx++;
            currentOffset++;
        }

        trickLeader = engine.playTrick(trickLeader, pendingPlayed[0], pendingPlayed[1], pendingPlayed[2]);
        currentOffset = 0;
        currentLedSuit = null;
        trickBanner = "Trick " + engine.getTricksPlayed() + "/10 won by " + players.get(trickLeader).getId();
        trickPauseActive = true;
        animManager.animateBatch(flights, 210);
        canvas.repaint();
        trickPauseTimer.start();
    }

    private void finishTrickPause() {
        trickPauseActive = false;
        if (engine.getTricksPlayed() == 10) {
            finalizeCurrentDeal();
            trickBanner = "DEAL COMPLETE — Final Scores Updated";
            statusLabel.setText("Deal scored! Click New Deal to start another round.");
            canvas.repaint();
            return;
        }
        clearTableCards();
        advanceBotsBeforeHuman();
    }

    private Card chooseHeuristicCard(Hand hand, Suit ledSuit, Suit trump) {
        List<Card> legal = hand.getCards().stream()
                .filter(c -> engine.isValidPlay(hand, c, ledSuit, trump))
                .toList();
        boolean isOffSuitDiscard = ledSuit != null
                && legal.get(0).suit() != ledSuit
                && legal.get(0).suit() != trump;
        if (isOffSuitDiscard) {
            return legal.stream().min(Comparator.naturalOrder()).orElseThrow();
        }
        return legal.stream().max(Comparator.naturalOrder()).orElseThrow();
    }

    private void clearTableCards() {
        tableCards[0] = null;
        tableCards[1] = null;
        tableCards[2] = null;
    }

    private Point getSeatOriginPoint(int seatIdx) {
        int w = canvas.getWidth();
        int h = canvas.getHeight();
        return switch (seatIdx) {
            case 1 -> new Point(w - 125, 132);
            case 2 -> new Point(35, 132);
            default -> new Point(w / 2 - CardRenderer.CARD_W / 2, h - CardRenderer.CARD_H - 35);
        };
    }

    private Point getTrickSlotPoint(int seatIdx) {
        int cx = canvas.getWidth() / 2;
        return switch (seatIdx) {
            case 1 -> new Point(cx + 58, 132);
            case 2 -> new Point(cx - 130, 132);
            default -> new Point(cx - 36, 200);
        };
    }

    private class PreferansCanvas extends JPanel {

        PreferansCanvas() {
            setBackground(CardRenderer.TABLE_FELT);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (autoTimer.isRunning() || trickPauseActive || animManager.isAnimating()) {
                        return;
                    }
                    handleHandClick(e.getPoint());
                }
            });
        }

        private void handleHandClick(Point p) {
            List<Card> displayed = awaitingDiscard ? twelveCardPool : players.get(0).getHand().getCards();
            if (displayed.isEmpty()) {
                return;
            }
            int spacing = Math.min(76, Math.max(48, (getWidth() - 120) / Math.max(1, displayed.size())));
            int totalW = (displayed.size() - 1) * spacing + CardRenderer.CARD_W;
            int startX = (getWidth() - totalW) / 2;
            int handY = getHeight() - CardRenderer.CARD_H - 35;

            for (int i = displayed.size() - 1; i >= 0; i--) {
                int cardX = startX + i * spacing;
                Rectangle rect = new Rectangle(cardX, handY, CardRenderer.CARD_W, CardRenderer.CARD_H);
                if (rect.contains(p)) {
                    Card clicked = displayed.get(i);
                    if (awaitingDiscard) {
                        handleDiscardSelection(clicked);
                    } else if (engine.getHighestContract() != null && engine.getWidow().isEmpty()
                            && engine.getTricksPlayed() < 10) {
                        handleHumanCardPlay(clicked, new Point(cardX, handY));
                    }
                    return;
                }
            }
        }

        private void handleDiscardSelection(Card clicked) {
            if (discardSelection.contains(clicked)) {
                discardSelection.remove(clicked);
            } else {
                discardSelection.add(clicked);
            }
            if (discardSelection.size() == 2) {
                try {
                    engine.claimWidowAndDiscard(discardSelection.get(0), discardSelection.get(1));
                    players.get(0).getHand().sort();
                    awaitingDiscard = false;
                    discardSelection.clear();
                    statusLabel.setText("Widow discarded. Tricks begin!");
                    advanceBotsBeforeHuman();
                } catch (GameStateException ex) {
                    discardSelection.clear();
                    statusLabel.setText("Discard error: " + ex.getMessage());
                }
            } else {
                statusLabel.setText("Selected 1 card to discard (" + clicked + "). Pick 1 more.");
            }
            canvas.repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int cx = w / 2;

            g.setColor(new Color(255, 213, 79));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
            g.drawString(trickBanner, 28, 30);

            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            int sbX = Math.max(420, w - 340);
            g.drawString("Player     Trk  Pool  Mtn  Whist", sbX, 24);
            for (int i = 0; i < players.size(); i++) {
                PreferansPlayer pl = players.get(i);
                String row = String.format("%-10s %3d  %4d  %3d  %5d",
                        pl.getId(), pl.getTricksWon(), pl.getPoolPoints(),
                        pl.getMountainPoints(), pl.getWhistPoints());
                g.drawString(row, sbX, 42 + i * 16);
            }

            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            g.drawString("West Bot (" + players.get(2).getHand().size() + ")", 30, 120);
            if (players.get(2).getHand().size() > 0) {
                CardRenderer.drawCardBack(g, 35, 132);
            }

            g.drawString("East Bot (" + players.get(1).getHand().size() + ")", w - 135, 120);
            if (players.get(1).getHand().size() > 0) {
                CardRenderer.drawCardBack(g, w - 125, 132);
            }

            if (!engine.getWidow().isEmpty()) {
                g.setColor(Color.WHITE);
                g.drawString("Widow (Talon)", cx - 48, 118);
                for (int i = 0; i < engine.getWidow().size(); i++) {
                    int wx = cx - 80 + i * 86;
                    if (awaitingDiscard) {
                        CardRenderer.drawCard(g, engine.getWidow().get(i), wx, 130, false, false);
                    } else {
                        CardRenderer.drawCardBack(g, wx, 130);
                    }
                }
            } else {
                Point westPt = getTrickSlotPoint(2);
                Point eastPt = getTrickSlotPoint(1);
                Point youPt = getTrickSlotPoint(0);
                drawSeatTrickSlot(g, tableCards[2], westPt.x, westPt.y, "WEST");
                drawSeatTrickSlot(g, tableCards[1], eastPt.x, eastPt.y, "EAST");
                drawSeatTrickSlot(g, tableCards[0], youPt.x, youPt.y, "YOU");
            }

            List<Card> displayed = awaitingDiscard ? twelveCardPool : players.get(0).getHand().getCards();
            int spacing = Math.min(76, Math.max(48, (w - 120) / Math.max(1, displayed.size())));
            int totalW = displayed.isEmpty() ? 0 : (displayed.size() - 1) * spacing + CardRenderer.CARD_W;
            int startX = (w - totalW) / 2;
            int handY = getHeight() - CardRenderer.CARD_H - 35;

            boolean highlightLegal = !awaitingDiscard
                    && engine.getHighestContract() != null
                    && engine.getWidow().isEmpty()
                    && !trickPauseActive
                    && engine.getTricksPlayed() < 10;
            Suit trump = engine.getHighestContract() == null ? null : engine.getHighestContract().getTrumpSuit();
            Hand humanHand = players.get(0).getHand();

            for (int i = 0; i < displayed.size(); i++) {
                Card c = displayed.get(i);
                boolean sel = awaitingDiscard && discardSelection.contains(c);
                boolean legal = highlightLegal && engine.isValidPlay(humanHand, c, currentLedSuit, trump);
                CardRenderer.drawCard(g, c, startX + i * spacing, sel ? handY - 14 : handY, sel, legal);
            }

            animManager.drawActive(g);
        }

        private void drawSeatTrickSlot(Graphics2D g, Card card, int x, int y, String label) {
            if (card != null && !animManager.isCardInFlight(card)) {
                CardRenderer.drawCard(g, card, x, y, false, false);
            } else {
                CardRenderer.drawEmptySlot(g, x, y, label, false);
            }
        }
    }
}