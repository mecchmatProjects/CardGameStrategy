package cardgames.ui.gui;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.exception.GameStateException;
import cardgames.poker.EvaluatedHand;
import cardgames.poker.PokerAnalyticsEngine;
import cardgames.poker.PokerHandEvaluator;
import cardgames.poker.TexasHoldemEngine;
import cardgames.poker.TexasHoldemEngine.PokerPlayer;
import cardgames.poker.TexasHoldemEngine.Stage;
import cardgames.ui.gui.CardAnimationManager.FlightSpec;

import javax.swing.JButton;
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
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Graphical Texas Hold'em Poker view supporting heads-up interactive betting,
 * staggered card-dealing animations, multi-hand simulation, and skip-to-results.
 */
public class PokerGuiPanel extends JPanel {

    private final Random random = new Random();
    private final PokerHandEvaluator evaluator = new PokerHandEvaluator();
    private final PokerAnalyticsEngine analytics = new PokerAnalyticsEngine();
    private final JLabel statusLabel = new JLabel("Ready for Texas Hold'em.");
    private final JButton autoHandButton = new JButton("Run Auto-Sim");
    private final JSpinner handsSpinner = new JSpinner(new SpinnerNumberModel(20, 1, 1000, 5));
    private final Timer autoTimer;
    private final PokerCanvas canvas;
    private final CardAnimationManager animManager;

    private TexasHoldemEngine engine;
    private PokerPlayer hero;
    private PokerPlayer bot;
    private int heroBankroll = 1000;
    private int botBankroll = 1000;
    private String bannerText = "PRE_FLOP";

    private int completedHands = 0;
    private int heroWins = 0;
    private int botWins = 0;
    private int splitPots = 0;

    public PokerGuiPanel() {
        super(new BorderLayout());
        this.canvas = new PokerCanvas();
        this.animManager = new CardAnimationManager(canvas);
        this.autoTimer = new Timer(520, e -> performAutoStreet());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton newHandBtn = new JButton("New Hand");
        JButton checkBtn = new JButton("Check / Advance");
        JButton betBtn = new JButton("Bet 50");
        JButton foldBtn = new JButton("Fold");
        JButton equityBtn = new JButton("Equity Hint");
        JButton skipBtn = new JButton("Skip to Results");
        JSlider speedSlider = new JSlider(80, 1000, 520);
        speedSlider.setInverted(true);
        speedSlider.setToolTipText("Simulation Speed");

        newHandBtn.addActionListener(e -> {
            resetBatchStats();
            startNewHand();
        });
        checkBtn.addActionListener(e -> {
            stopAutoHand();
            handleCheckOrAdvance();
        });
        betBtn.addActionListener(e -> {
            stopAutoHand();
            handleBet(50);
        });
        foldBtn.addActionListener(e -> {
            stopAutoHand();
            handleFold();
        });
        equityBtn.addActionListener(e -> showEquityHint());
        autoHandButton.addActionListener(e -> toggleAutoHand());
        skipBtn.addActionListener(e -> skipAllToResults());
        speedSlider.addChangeListener(e -> autoTimer.setDelay(speedSlider.getValue()));

        controls.add(newHandBtn);
        controls.add(checkBtn);
        controls.add(betBtn);
        controls.add(foldBtn);
        controls.add(equityBtn);
        controls.add(new JLabel("Hands:"));
        controls.add(handsSpinner);
        controls.add(autoHandButton);
        controls.add(skipBtn);
        controls.add(new JLabel("Speed:"));
        controls.add(speedSlider);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT));
        footer.add(statusLabel);

        add(controls, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        startNewHand();
    }

    private int currentAnimDurationMs() {
        return Math.min(260, Math.max(80, autoTimer.getDelay() / 2));
    }

    private void resetBatchStats() {
        completedHands = 0;
        heroWins = 0;
        botWins = 0;
        splitPots = 0;
    }

    private void startNewHand() {
        stopAutoHand();
        animManager.cancelAll();
        dealFreshHand(true);
        statusLabel.setText("Your turn: Check, Bet 50, Fold, or run a multi-hand simulation.");
        canvas.repaint();
    }

    private void dealFreshHand(boolean animate) {
        if (heroBankroll < 40 || botBankroll < 40) {
            heroBankroll = 1000;
            botBankroll = 1000;
        }
        Deck deck = Deck.createStandard52Deck();
        deck.shuffle(random);
        hero = new PokerPlayer("You", heroBankroll);
        bot = new PokerPlayer("Bot", botBankroll);
        engine = new TexasHoldemEngine(deck, List.of(hero, bot));
        engine.placeBet("You", 20);
        engine.placeBet("Bot", 20);
        bannerText = "Stage: PRE_FLOP | Blinds Posted (20/20)";

        if (animate && canvas.getWidth() > 0) {
            Point deckPt = getDeckPoint();
            List<FlightSpec> dealFlights = new ArrayList<>(4);
            List<Card> heroCards = hero.getHand().getCards();
            List<Card> botCards = bot.getHand().getCards();
            int stagger = Math.min(70, currentAnimDurationMs() / 3);
            for (int i = 0; i < 2; i++) {
                dealFlights.add(new FlightSpec(heroCards.get(i), false, deckPt, getHeroCardPoint(i), i * 2 * stagger));
                dealFlights.add(new FlightSpec(botCards.get(i), true, deckPt, getBotCardPoint(i), (i * 2 + 1) * stagger));
            }
            animManager.animateBatch(dealFlights, currentAnimDurationMs());
        }
    }

    private void advanceStageWithAnimation() {
        int prevBoardSize = engine.getCommunityCards().size();
        engine.advanceStage();
        List<Card> board = engine.getCommunityCards();
        if (canvas.getWidth() > 0 && board.size() > prevBoardSize) {
            Point deckPt = getDeckPoint();
            List<FlightSpec> flights = new ArrayList<>(board.size() - prevBoardSize);
            int stagger = Math.min(80, currentAnimDurationMs() / 3);
            for (int i = prevBoardSize; i < board.size(); i++) {
                flights.add(new FlightSpec(board.get(i), false, deckPt, getBoardCardPoint(i), (i - prevBoardSize) * stagger));
            }
            animManager.animateBatch(flights, currentAnimDurationMs());
        }
    }

    private void toggleAutoHand() {
        if (autoTimer.isRunning()) {
            stopAutoHand();
        } else {
            int target = (Integer) handsSpinner.getValue();
            if (completedHands >= target) {
                resetBatchStats();
                dealFreshHand(true);
            } else if (engine.isShowdownResolved()) {
                dealFreshHand(true);
            }
            autoHandButton.setText("Pause Auto-Sim");
            autoTimer.start();
        }
    }

    private void stopAutoHand() {
        autoTimer.stop();
        autoHandButton.setText("Run Auto-Sim");
    }

    private void performAutoStreet() {
        if (animManager.isAnimating()) {
            return;
        }
        int target = (Integer) handsSpinner.getValue();
        if (engine.isShowdownResolved()) {
            if (completedHands >= target) {
                stopAutoHand();
                showBatchSummary(target);
                return;
            }
            dealFreshHand(true);
            statusLabel.setText(String.format("Starting Hand %d/%d...", completedHands + 1, target));
            canvas.repaint();
            return;
        }

        if (engine.getCurrentStage() == Stage.RIVER || engine.getCurrentStage() == Stage.SHOWDOWN) {
            finishShowdown();
            if (completedHands >= target) {
                stopAutoHand();
                showBatchSummary(target);
            }
            return;
        }

        if (random.nextBoolean() && hero.getChips() >= 50 && bot.getChips() >= 50) {
            handleBet(50);
        } else {
            handleCheckOrAdvance();
        }
    }

    private void skipAllToResults() {
        stopAutoHand();
        animManager.cancelAll();
        int target = (Integer) handsSpinner.getValue();
        if (completedHands >= target) {
            resetBatchStats();
            dealFreshHand(false);
        }

        while (completedHands < target) {
            if (engine.isShowdownResolved()) {
                dealFreshHand(false);
            }
            while (!engine.isShowdownResolved()) {
                if (engine.getCurrentStage() == Stage.RIVER || engine.getCurrentStage() == Stage.SHOWDOWN) {
                    finishShowdownSilent();
                } else {
                    if (random.nextBoolean() && hero.getChips() >= 50 && bot.getChips() >= 50) {
                        engine.placeBet("You", 50);
                        engine.placeBet("Bot", 50);
                    }
                    engine.advanceStage();
                }
            }
        }

        statusLabel.setText(String.format("Skipped to results: %d hands modeled (You: %d | Bot: %d | Splits: %d).",
                completedHands, heroWins, botWins, splitPots));
        canvas.repaint();
        showBatchSummary(target);
    }

    private void handleCheckOrAdvance() {
        if (animManager.isAnimating()) {
            return;
        }
        if (engine.isShowdownResolved()) {
            statusLabel.setText("Hand finished. Click New Hand to deal again.");
            return;
        }
        if (engine.getCurrentStage() == Stage.RIVER) {
            finishShowdown();
        } else {
            advanceStageWithAnimation();
            bannerText = "Stage: " + engine.getCurrentStage() + " | Both players checked.";
            statusLabel.setText("Dealt " + engine.getCurrentStage() + ".");
        }
        canvas.repaint();
    }

    private void handleBet(int amount) {
        if (animManager.isAnimating()) {
            return;
        }
        if (engine.isShowdownResolved()) {
            statusLabel.setText("Hand finished. Click New Hand to deal again.");
            return;
        }
        try {
            int wager = Math.min(amount, Math.min(hero.getChips(), bot.getChips()));
            if (wager > 0) {
                engine.placeBet("You", wager);
                engine.placeBet("Bot", wager);
            }
            if (engine.getCurrentStage() == Stage.RIVER) {
                finishShowdown();
            } else {
                advanceStageWithAnimation();
                bannerText = "Stage: " + engine.getCurrentStage() + " | Bet " + wager + " called by Bot.";
                statusLabel.setText("Bot called " + wager + ". Advanced to " + engine.getCurrentStage() + ".");
            }
            canvas.repaint();
        } catch (GameStateException ex) {
            statusLabel.setText("Bet error: " + ex.getMessage());
        }
    }

    private void handleFold() {
        if (engine.isShowdownResolved()) {
            return;
        }
        animManager.cancelAll();
        engine.fold("You");
        finishShowdown();
    }

    private void finishShowdown() {
        String names = finishShowdownSilent();
        statusLabel.setText(String.format("Hand %d complete. Winner(s): %s | Record: You %d - Bot %d (Splits %d)",
                completedHands, names, heroWins, botWins, splitPots));
        canvas.repaint();
    }

    private String finishShowdownSilent() {
        List<PokerPlayer> winners = engine.resolveShowdown();
        heroBankroll = hero.getChips();
        botBankroll = bot.getChips();
        completedHands++;
        if (winners.size() > 1) {
            splitPots++;
        } else if ("You".equals(winners.get(0).getId())) {
            heroWins++;
        } else {
            botWins++;
        }
        String names = String.join(", ", winners.stream().map(PokerPlayer::getId).toList());
        bannerText = "SHOWDOWN WINNER: " + names;
        return names;
    }

    private void showBatchSummary(int target) {
        double heroRate = completedHands == 0 ? 0.0 : (heroWins * 100.0) / completedHands;
        double botRate = completedHands == 0 ? 0.0 : (botWins * 100.0) / completedHands;
        String summary = String.format(Locale.US,
                "Texas Hold'em Simulation Summary (%d/%d hands)\n\n"
                        + "Your Wins  : %d (%.1f%%)\n"
                        + "Bot Wins   : %d (%.1f%%)\n"
                        + "Split Pots : %d\n"
                        + "Final Stacks -> You: %d | Bot: %d",
                completedHands, target, heroWins, heroRate, botWins, botRate, splitPots, heroBankroll, botBankroll);
        JOptionPane.showMessageDialog(this, summary, "Poker Batch Results", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showEquityHint() {
        double equity = analytics.calculateMonteCarloEquity(
                hero.getHand().getCards(), engine.getCommunityCards(), 1, 500, 42L);
        statusLabel.setText(String.format(Locale.US,
                "Monte Carlo Heads-Up Equity Estimate: %.1f%% (500 rollouts)", equity * 100.0));
    }

    private String evaluateIfPossible(PokerPlayer player) {
        if (engine.getCommunityCards().size() < 3) {
            return "";
        }
        List<Card> pool = new ArrayList<>(engine.getCommunityCards());
        pool.addAll(player.getHand().getCards());
        EvaluatedHand eval = evaluator.evaluateBestHand(pool);
        return " [" + eval.category().getLabel() + "]";
    }

    private Point getDeckPoint() {
        int cx = canvas.getWidth() / 2;
        int boardStartX = cx - (5 * 84) / 2;
        return new Point(Math.max(24, boardStartX - 102), 215);
    }

    private Point getBoardCardPoint(int idx) {
        int cx = canvas.getWidth() / 2;
        int boardStartX = cx - (5 * 84) / 2;
        return new Point(boardStartX + idx * 84, 215);
    }

    private Point getBotCardPoint(int idx) {
        int cx = canvas.getWidth() / 2;
        return new Point(cx - 80 + idx * 86, 48);
    }

    private Point getHeroCardPoint(int idx) {
        int cx = canvas.getWidth() / 2;
        return new Point(cx - 80 + idx * 86, 380);
    }

    private class PokerCanvas extends JPanel {

        PokerCanvas() {
            setBackground(CardRenderer.TABLE_FELT);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int cx = getWidth() / 2;

            // Visible Deck stack for dealing animations
            Point deckPt = getDeckPoint();
            CardRenderer.drawCardBack(g, deckPt.x, deckPt.y);
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            g.drawString("DECK", deckPt.x + 18, deckPt.y + CardRenderer.CARD_H + 16);

            // Bot Area (Top)
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
            String botRank = engine.isShowdownResolved() ? evaluateIfPossible(bot) : "";
            g.drawString("Bot — Chips: " + bot.getChips() + botRank, cx - 105, 36);
            List<Card> botCards = bot.getHand().getCards();
            for (int i = 0; i < botCards.size(); i++) {
                Card c = botCards.get(i);
                Point pt = getBotCardPoint(i);
                if (!animManager.isCardInFlight(c)) {
                    if (engine.isShowdownResolved()) {
                        CardRenderer.drawCard(g, c, pt.x, pt.y, false, false);
                    } else {
                        CardRenderer.drawCardBack(g, pt.x, pt.y);
                    }
                }
            }

            // Center Community Board & Pot Banner
            g.setColor(new Color(255, 213, 79));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
            g.drawString(bannerText + "   |   POT: " + engine.getPot(), cx - 220, 195);

            List<Card> board = engine.getCommunityCards();
            for (int i = 0; i < 5; i++) {
                Point pt = getBoardCardPoint(i);
                if (i < board.size() && !animManager.isCardInFlight(board.get(i))) {
                    CardRenderer.drawCard(g, board.get(i), pt.x, pt.y, false, false);
                } else {
                    CardRenderer.drawEmptySlot(g, pt.x, pt.y, "BOARD", false);
                }
            }

            // Hero Area (Bottom)
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
            String heroRank = evaluateIfPossible(hero);
            g.drawString("You — Chips: " + hero.getChips() + heroRank, cx - 105, 368);
            List<Card> heroCards = hero.getHand().getCards();
            for (int i = 0; i < heroCards.size(); i++) {
                Card c = heroCards.get(i);
                Point pt = getHeroCardPoint(i);
                if (!animManager.isCardInFlight(c)) {
                    CardRenderer.drawCard(g, c, pt.x, pt.y, false, true);
                }
            }

            animManager.drawActive(g);
        }
    }
}