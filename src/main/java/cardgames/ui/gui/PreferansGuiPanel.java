package cardgames.ui.gui;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Hand;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;
import cardgames.preferans.PreferansContract;
import cardgames.preferans.PreferansGameEngine;
import cardgames.preferans.PreferansGameEngine.PreferansPlayer;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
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
import java.util.Random;

/**
 * Graphical 3-player Classic Preferans view supporting contract bidding,
 * visual widow discard, interactive trick-taking, and animated auto-deal playback.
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
    private final JButton autoDealButton = new JButton("Run Auto-Deal");
    private final JLabel statusLabel = new JLabel("Choose a contract or click Run Auto-Deal.");
    private final Timer autoTimer;
    private final Timer trickPauseTimer;
    private final PreferansCanvas canvas;

    private PreferansGameEngine engine;
    private List<PreferansPlayer> players;
    private final List<Card> discardSelection = new ArrayList<>();
    private List<Card> twelveCardPool = new ArrayList<>();
    private boolean awaitingDiscard = false;
    private boolean trickPauseActive = false;

    private int trickLeader = 0;
    private int currentOffset = 0;
    private Suit currentLedSuit = null;
    private final Card[] pendingPlayed = new Card[3];
    private final Card[] tableCards = new Card[3];
    private String trickBanner = "Bidding Phase";

    public PreferansGuiPanel() {
        super(new BorderLayout());
        this.canvas = new PreferansCanvas();
        this.autoTimer = new Timer(650, e -> performAutoStep());
        this.trickPauseTimer = new Timer(850, e -> finishTrickPause());
        this.trickPauseTimer.setRepeats(false);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton newDealBtn = new JButton("New Deal");

        newDealBtn.addActionListener(e -> startNewDeal());
        bidButton.addActionListener(e -> confirmManualBid());
        autoDealButton.addActionListener(e -> toggleAutoDeal());

        controls.add(newDealBtn);
        controls.add(new JLabel("Contract:"));
        controls.add(contractBox);
        controls.add(bidButton);
        controls.add(autoDealButton);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT));
        footer.add(statusLabel);

        add(controls, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        startNewDeal();
    }

    private void startNewDeal() {
        stopTimers();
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
        trickLeader = 0;
        currentOffset = 0;
        currentLedSuit = null;
        clearTableCards();

        bidButton.setEnabled(true);
        contractBox.setEnabled(true);
        trickBanner = "Bidding Phase — Select a contract or Run Auto-Deal";
        statusLabel.setText("10 cards dealt to each player + 2-card Widow.");
        canvas.repaint();
    }

    private void stopTimers() {
        autoTimer.stop();
        trickPauseTimer.stop();
        autoDealButton.setText("Run Auto-Deal");
    }

    private void toggleAutoDeal() {
        if (autoTimer.isRunning()) {
            stopTimers();
        } else {
            if (engine.getTricksPlayed() == 10) {
                startNewDeal();
            }
            trickPauseTimer.stop();
            trickPauseActive = false;
            autoDealButton.setText("Pause Auto-Deal");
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
        if (engine.getHighestContract() == null) {
            PreferansContract chosen = (PreferansContract) contractBox.getSelectedItem();
            engine.submitBid(0, chosen);
            bidButton.setEnabled(false);
            contractBox.setEnabled(false);
            trickBanner = "Auto Bid: " + chosen + " (Widow ready)";
            statusLabel.setText("Declarer won bid " + chosen + ".");
            canvas.repaint();
            return;
        }
        if (!engine.getWidow().isEmpty()) {
            Suit trump = engine.getHighestContract().getTrumpSuit();
            List<Card> pool = new ArrayList<>(players.get(0).getHand().getCards());
            pool.addAll(engine.getWidow());
            pool.sort(Comparator
                    .comparing((Card c) -> c.suit() == trump ? 1 : 0)
                    .thenComparingInt(c -> c.rank().getNumericValue()));
            engine.claimWidowAndDiscard(pool.get(0), pool.get(1));
            players.get(0).getHand().sort();
            awaitingDiscard = false;
            trickBanner = "Widow exchanged. Starting Trick 1/10.";
            statusLabel.setText("Discarded " + pool.get(0) + " and " + pool.get(1) + ".");
            canvas.repaint();
            return;
        }
        if (engine.getTricksPlayed() >= 10) {
            stopTimers();
            return;
        }

        // Play an entire trick in one animated step
        clearTableCards();
        Suit trump = engine.getHighestContract().getTrumpSuit();
        Suit led = null;
        Card[] played = new Card[3];
        for (int offset = 0; offset < 3; offset++) {
            int pIdx = (trickLeader + offset) % 3;
            Hand hand = players.get(pIdx).getHand();
            Card chosen = chooseHeuristicCard(hand, led, trump);
            played[offset] = chosen;
            tableCards[pIdx] = chosen;
            if (offset == 0) {
                led = chosen.suit();
            }
        }
        trickLeader = engine.playTrick(trickLeader, played[0], played[1], played[2]);
        currentOffset = 0;
        currentLedSuit = null;

        if (engine.getTricksPlayed() == 10) {
            engine.scoreDeal();
            stopTimers();
            trickBanner = "DEAL COMPLETE — Final Pool / Mountain / Whist Scores Below";
            statusLabel.setText("All 10 tricks scored! Click New Deal to play again.");
        } else {
            trickBanner = "Trick " + engine.getTricksPlayed() + "/10 won by " + players.get(trickLeader).getId();
            statusLabel.setText("Next leader: " + players.get(trickLeader).getId());
        }
        canvas.repaint();
    }

    private void advanceBotsBeforeHuman() {
        if (engine.getTricksPlayed() >= 10) {
            return;
        }
        Suit trump = engine.getHighestContract().getTrumpSuit();
        while (currentOffset < 3 && (trickLeader + currentOffset) % 3 != 0) {
            int pIdx = (trickLeader + currentOffset) % 3;
            Hand hand = players.get(pIdx).getHand();
            Card botCard = chooseHeuristicCard(hand, currentLedSuit, trump);
            pendingPlayed[currentOffset] = botCard;
            tableCards[pIdx] = botCard;
            if (currentOffset == 0) {
                currentLedSuit = botCard.suit();
            }
            currentOffset++;
        }
        trickBanner = "Trick " + (engine.getTricksPlayed() + 1) + "/10 — Your turn (green cards are legal)";
        canvas.repaint();
    }

    private void handleHumanCardPlay(Card candidate) {
        Suit trump = engine.getHighestContract().getTrumpSuit();
        Hand humanHand = players.get(0).getHand();
        if (!engine.isValidPlay(humanHand, candidate, currentLedSuit, trump)) {
            statusLabel.setText("Illegal card: follow led suit or play trump if void.");
            return;
        }
        pendingPlayed[currentOffset] = candidate;
        tableCards[0] = candidate;
        if (currentOffset == 0) {
            currentLedSuit = candidate.suit();
        }
        currentOffset++;

        // Remaining bots finish the trick
        while (currentOffset < 3) {
            int pIdx = (trickLeader + currentOffset) % 3;
            Hand botHand = players.get(pIdx).getHand();
            Card botCard = chooseHeuristicCard(botHand, currentLedSuit, trump);
            pendingPlayed[currentOffset] = botCard;
            tableCards[pIdx] = botCard;
            currentOffset++;
        }

        trickLeader = engine.playTrick(trickLeader, pendingPlayed[0], pendingPlayed[1], pendingPlayed[2]);
        currentOffset = 0;
        currentLedSuit = null;
        trickBanner = "Trick " + engine.getTricksPlayed() + "/10 won by " + players.get(trickLeader).getId();
        trickPauseActive = true;
        canvas.repaint();
        trickPauseTimer.start();
    }

    private void finishTrickPause() {
        trickPauseActive = false;
        if (engine.getTricksPlayed() == 10) {
            engine.scoreDeal();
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

    private class PreferansCanvas extends JPanel {

        PreferansCanvas() {
            setBackground(CardRenderer.TABLE_FELT);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (autoTimer.isRunning() || trickPauseActive) {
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
                Rectangle rect = new Rectangle(startX + i * spacing, handY, CardRenderer.CARD_W, CardRenderer.CARD_H);
                if (rect.contains(p)) {
                    Card clicked = displayed.get(i);
                    if (awaitingDiscard) {
                        handleDiscardSelection(clicked);
                    } else if (engine.getHighestContract() != null && engine.getWidow().isEmpty()
                            && engine.getTricksPlayed() < 10) {
                        handleHumanCardPlay(clicked);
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

            // Header Banner
            g.setColor(new Color(255, 213, 79));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
            g.drawString(trickBanner, 28, 30);

            // Scoreboard (Top-Right)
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

            // West Bot (Left) & East Bot (Right)
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            g.drawString("West Bot (" + players.get(2).getHand().size() + ")", 30, 120);
            if (players.get(2).getHand().size() > 0) {
                CardRenderer.drawCardBack(g, 35, 132);
            }

            g.drawString("East Bot (" + players.get(1).getHand().size() + ")", w - 135, 120);
            if (players.get(1).getHand().size() > 0) {
                CardRenderer.drawCardBack(g, w - 125, 132);
            }

            // Center Trick Slots or Widow Display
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
                // West trick card
                drawSeatTrickSlot(g, tableCards[2], cx - 130, 132, "WEST");
                // East trick card
                drawSeatTrickSlot(g, tableCards[1], cx + 58, 132, "EAST");
                // Human trick card
                drawSeatTrickSlot(g, tableCards[0], cx - 36, 200, "YOU");
            }

            // Human Hand (Bottom)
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
        }

        private void drawSeatTrickSlot(Graphics2D g, Card card, int x, int y, String label) {
            if (card != null) {
                CardRenderer.drawCard(g, card, x, y, false, false);
            } else {
                CardRenderer.drawEmptySlot(g, x, y, label, false);
            }
        }
    }
}