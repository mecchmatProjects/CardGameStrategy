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

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Graphical Texas Hold'em Poker view supporting heads-up interactive betting
 * and automated street-by-street hand simulation.
 */
public class PokerGuiPanel extends JPanel {

    private final Random random = new Random();
    private final PokerHandEvaluator evaluator = new PokerHandEvaluator();
    private final PokerAnalyticsEngine analytics = new PokerAnalyticsEngine();
    private final JLabel statusLabel = new JLabel("Ready for Texas Hold'em.");
    private final JButton autoHandButton = new JButton("Run Auto-Hand");
    private final Timer autoTimer;
    private final PokerCanvas canvas;

    private TexasHoldemEngine engine;
    private PokerPlayer hero;
    private PokerPlayer bot;
    private int heroBankroll = 1000;
    private int botBankroll = 1000;
    private String bannerText = "PRE_FLOP";

    public PokerGuiPanel() {
        super(new BorderLayout());
        this.canvas = new PokerCanvas();
        this.autoTimer = new Timer(850, e -> performAutoStreet());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton newHandBtn = new JButton("New Hand");
        JButton checkBtn = new JButton("Check / Advance");
        JButton betBtn = new JButton("Bet 50");
        JButton foldBtn = new JButton("Fold");
        JButton equityBtn = new JButton("Equity Hint");

        newHandBtn.addActionListener(e -> startNewHand());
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

        controls.add(newHandBtn);
        controls.add(checkBtn);
        controls.add(betBtn);
        controls.add(foldBtn);
        controls.add(equityBtn);
        controls.add(autoHandButton);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT));
        footer.add(statusLabel);

        add(controls, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        startNewHand();
    }

    private void startNewHand() {
        stopAutoHand();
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
        statusLabel.setText("Your turn: Check, Bet 50, Fold, or click Run Auto-Hand.");
        canvas.repaint();
    }

    private void toggleAutoHand() {
        if (autoTimer.isRunning()) {
            stopAutoHand();
        } else {
            if (engine.isShowdownResolved()) {
                startNewHand();
            }
            autoHandButton.setText("Pause Auto-Hand");
            autoTimer.start();
        }
    }

    private void stopAutoHand() {
        autoTimer.stop();
        autoHandButton.setText("Run Auto-Hand");
    }

    private void performAutoStreet() {
        if (engine.isShowdownResolved()) {
            stopAutoHand();
            return;
        }
        if (engine.getCurrentStage() == Stage.RIVER || engine.getCurrentStage() == Stage.SHOWDOWN) {
            finishShowdown();
            stopAutoHand();
            return;
        }
        if (random.nextBoolean() && hero.getChips() >= 50 && bot.getChips() >= 50) {
            handleBet(50);
        } else {
            handleCheckOrAdvance();
        }
    }

    private void handleCheckOrAdvance() {
        if (engine.isShowdownResolved()) {
            statusLabel.setText("Hand finished. Click New Hand to deal again.");
            return;
        }
        if (engine.getCurrentStage() == Stage.RIVER) {
            finishShowdown();
        } else {
            engine.advanceStage();
            bannerText = "Stage: " + engine.getCurrentStage() + " | Both players checked.";
            statusLabel.setText("Dealt " + engine.getCurrentStage() + ".");
        }
        canvas.repaint();
    }

    private void handleBet(int amount) {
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
                engine.advanceStage();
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
        engine.fold("You");
        finishShowdown();
    }

    private void finishShowdown() {
        List<PokerPlayer> winners = engine.resolveShowdown();
        heroBankroll = hero.getChips();
        botBankroll = bot.getChips();
        String names = String.join(", ", winners.stream().map(PokerPlayer::getId).toList());
        bannerText = "SHOWDOWN WINNER: " + names;
        statusLabel.setText("Hand complete. Winner(s): " + names + ". Click New Hand for next deal.");
        canvas.repaint();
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

            // Bot Area (Top)
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
            String botRank = engine.isShowdownResolved() ? evaluateIfPossible(bot) : "";
            g.drawString("Bot — Chips: " + bot.getChips() + botRank, cx - 105, 36);
            List<Card> botCards = bot.getHand().getCards();
            for (int i = 0; i < botCards.size(); i++) {
                int x = cx - 80 + i * 86;
                if (engine.isShowdownResolved()) {
                    CardRenderer.drawCard(g, botCards.get(i), x, 48, false, false);
                } else {
                    CardRenderer.drawCardBack(g, x, 48);
                }
            }

            // Center Community Board & Pot Banner
            g.setColor(new Color(255, 213, 79));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
            g.drawString(bannerText + "   |   POT: " + engine.getPot(), cx - 220, 195);

            List<Card> board = engine.getCommunityCards();
            int boardStartX = cx - (5 * 84) / 2;
            for (int i = 0; i < 5; i++) {
                int bx = boardStartX + i * 84;
                if (i < board.size()) {
                    CardRenderer.drawCard(g, board.get(i), bx, 215, false, false);
                } else {
                    CardRenderer.drawEmptySlot(g, bx, 215, "BOARD", false);
                }
            }

            // Hero Area (Bottom)
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
            String heroRank = evaluateIfPossible(hero);
            g.drawString("You — Chips: " + hero.getChips() + heroRank, cx - 105, 368);
            List<Card> heroCards = hero.getHand().getCards();
            for (int i = 0; i < heroCards.size(); i++) {
                int x = cx - 80 + i * 86;
                CardRenderer.drawCard(g, heroCards.get(i), x, 380, false, true);
            }
        }
    }
}