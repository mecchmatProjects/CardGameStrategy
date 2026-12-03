package cardgames.ui.gui;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Rank;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;
import cardgames.solitaire.KlondikeGame;
import cardgames.solitaire.KlondikeGame.TableauPile;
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
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;

/**
 * Graphical Klondike Solitaire view with click-to-move manual play,
 * smooth card-sliding animations, multi-game auto-simulation, and skip-to-results.
 */
public class SolitaireGuiPanel extends JPanel {

    private static final int MAX_AUTO_STEPS_PER_GAME = 200;
    private static final Rank[] SOLITAIRE_ORDER = {
            Rank.ACE, Rank.TWO, Rank.THREE, Rank.FOUR, Rank.FIVE, Rank.SIX, Rank.SEVEN,
            Rank.EIGHT, Rank.NINE, Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING
    };

    private static final int TOP_Y = 24;
    private static final int TABLEAU_Y = 152;
    private static final int START_X = 36;
    private static final int COL_STEP_X = 98;
    private static final int FACE_DOWN_OFFSET = 10;
    private static final int FACE_UP_OFFSET = 24;

    private final Random random = new Random();
    private final JLabel statusLabel = new JLabel("Click Stock/Cards to play, or run a simulation.");
    private final JButton autoPlayButton = new JButton("Run Auto-Sim");
    private final JSpinner gamesSpinner = new JSpinner(new SpinnerNumberModel(10, 1, 1000, 1));
    private final Timer autoTimer;
    private final BoardCanvas canvas;
    private final CardAnimationManager animManager;

    private KlondikeGame game;
    private boolean wasteSelected = false;
    private int selectedCol = -1;
    private int selectedFaceUpIdx = -1;
    private int consecutiveStockDraws = 0;
    private int currentGameSteps = 0;
    private boolean currentGameRecorded = false;

    private int completedGames = 0;
    private int batchWins = 0;
    private int batchFoundationSum = 0;
    private double batchEfficiencySum = 0.0;

    public SolitaireGuiPanel() {
        super(new BorderLayout());
        this.canvas = new BoardCanvas();
        this.animManager = new CardAnimationManager(canvas);
        this.autoTimer = new Timer(280, e -> performAutoStep());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton newDealBtn = new JButton("New Deal");
        JButton stepBtn = new JButton("Step 1 Move");
        JButton skipBtn = new JButton("Skip to Results");
        JSlider speedSlider = new JSlider(60, 800, 280);
        speedSlider.setInverted(true);
        speedSlider.setToolTipText("Simulation Speed");

        newDealBtn.addActionListener(e -> {
            resetBatchCounters();
            startNewDeal();
        });
        stepBtn.addActionListener(e -> {
            stopAutoPlay();
            performSingleMoveOnly();
        });
        autoPlayButton.addActionListener(e -> toggleAutoPlay());
        skipBtn.addActionListener(e -> skipAllToResults());
        speedSlider.addChangeListener(e -> autoTimer.setDelay(speedSlider.getValue()));

        controls.add(newDealBtn);
        controls.add(new JLabel("Games:"));
        controls.add(gamesSpinner);
        controls.add(autoPlayButton);
        controls.add(stepBtn);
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
        return Math.min(220, Math.max(70, autoTimer.getDelay() - 40));
    }

    private void resetBatchCounters() {
        completedGames = 0;
        batchWins = 0;
        batchFoundationSum = 0;
        batchEfficiencySum = 0.0;
    }

    private void startNewDeal() {
        stopAutoPlay();
        animManager.cancelAll();
        dealFreshBoard();
        updateStatus("New Klondike deal ready.");
        canvas.repaint();
    }

    private void dealFreshBoard() {
        Deck deck = Deck.createStandard52Deck();
        deck.shuffle(random);
        game = new KlondikeGame(deck);
        clearSelection();
        consecutiveStockDraws = 0;
        currentGameSteps = 0;
        currentGameRecorded = false;
    }

    private void toggleAutoPlay() {
        if (autoTimer.isRunning()) {
            stopAutoPlay();
        } else {
            clearSelection();
            int target = (Integer) gamesSpinner.getValue();
            if (completedGames >= target) {
                resetBatchCounters();
                dealFreshBoard();
            }
            autoPlayButton.setText("Pause Auto-Sim");
            autoTimer.start();
        }
    }

    private void stopAutoPlay() {
        autoTimer.stop();
        autoPlayButton.setText("Run Auto-Sim");
    }

    private void performSingleMoveOnly() {
        if (animManager.isAnimating()) {
            return;
        }
        if (game.isGameWon()) {
            updateStatus("Game already won.");
            canvas.repaint();
            return;
        }
        String moveDesc = executeGreedyStep(true);
        if (moveDesc == null) {
            updateStatus("No productive moves remaining.");
        } else {
            currentGameSteps++;
            updateStatus("Step: " + moveDesc);
        }
        canvas.repaint();
    }

    private void performAutoStep() {
        if (animManager.isAnimating()) {
            return;
        }
        int target = (Integer) gamesSpinner.getValue();
        if (currentGameRecorded) {
            if (completedGames >= target) {
                stopAutoPlay();
                showBatchSummary(target);
                return;
            }
            dealFreshBoard();
        }

        if (game.isGameWon() || currentGameSteps >= MAX_AUTO_STEPS_PER_GAME) {
            recordCurrentGame();
            finishOrContinueBatch(target);
            return;
        }

        String moveDesc = executeGreedyStep(true);
        if (moveDesc == null) {
            recordCurrentGame();
            finishOrContinueBatch(target);
        } else {
            currentGameSteps++;
            updateStatus(String.format("Game %d/%d — Auto: %s", completedGames + 1, target, moveDesc));
        }
        canvas.repaint();
    }

    private void finishOrContinueBatch(int target) {
        if (completedGames >= target) {
            stopAutoPlay();
            updateStatus(String.format("Batch finished (%d/%d games).", completedGames, target));
            canvas.repaint();
            showBatchSummary(target);
        } else {
            updateStatus(String.format("Finished game %d/%d. Dealing next...", completedGames, target));
            canvas.repaint();
        }
    }

    private void skipAllToResults() {
        stopAutoPlay();
        animManager.cancelAll();
        int target = (Integer) gamesSpinner.getValue();
        if (completedGames >= target) {
            resetBatchCounters();
            dealFreshBoard();
        }

        while (completedGames < target) {
            if (currentGameRecorded) {
                dealFreshBoard();
            }
            while (!game.isGameWon() && currentGameSteps < MAX_AUTO_STEPS_PER_GAME) {
                if (executeGreedyStep(false) == null) {
                    break;
                }
                currentGameSteps++;
            }
            recordCurrentGame();
        }

        updateStatus(String.format("Skipped to results: %d games modeled.", completedGames));
        canvas.repaint();
        showBatchSummary(target);
    }

    private void recordCurrentGame() {
        if (currentGameRecorded) {
            return;
        }
        currentGameRecorded = true;
        completedGames++;
        if (game.isGameWon()) {
            batchWins++;
        }
        batchFoundationSum += game.getFoundationCardCount();
        batchEfficiencySum += game.getMoveEfficiency();
    }

    private void showBatchSummary(int target) {
        double avgFoundations = completedGames == 0 ? 0.0 : (double) batchFoundationSum / completedGames;
        double avgEff = completedGames == 0 ? 0.0 : (batchEfficiencySum / completedGames) * 100.0;
        double winRate = completedGames == 0 ? 0.0 : (batchWins * 100.0) / completedGames;
        String summary = String.format(Locale.US,
                "Klondike Solitaire Simulation Summary (%d/%d games)\n\n"
                        + "Games Won             : %d (%.2f%%)\n"
                        + "Avg Foundation Cards  : %.2f / 52 (%.1f%%)\n"
                        + "Avg Move Efficiency   : %.1f%%",
                completedGames, target, batchWins, winRate,
                avgFoundations, (avgFoundations / 52.0) * 100.0, avgEff);
        JOptionPane.showMessageDialog(this, summary, "Solitaire Batch Results", JOptionPane.INFORMATION_MESSAGE);
    }

    private String executeGreedyStep(boolean animate) {
        for (int col = 0; col < 7; col++) {
            TableauPile pile = game.getTableau().get(col);
            if (!pile.isEmpty() && game.canMoveToFoundation(pile.topCard())) {
                Card moved = pile.topCard();
                performTableauToFoundation(col, animate);
                consecutiveStockDraws = 0;
                return "Moved " + moved + " from Col " + (col + 1) + " to Foundation.";
            }
        }
        Optional<Card> wasteTop = game.peekWaste();
        if (wasteTop.isPresent() && game.canMoveToFoundation(wasteTop.get())) {
            Card moved = wasteTop.get();
            performWasteToFoundation(animate);
            consecutiveStockDraws = 0;
            return "Moved " + moved + " from Waste to Foundation.";
        }
        for (int src = 0; src < 7; src++) {
            TableauPile pile = game.getTableau().get(src);
            if (!pile.isEmpty()) {
                Card leading = pile.getFaceUp().get(0);
                if (leading.rank() == Rank.KING && pile.getFaceDownCount() == 0) {
                    continue;
                }
                for (int dst = 0; dst < 7; dst++) {
                    if (src != dst && game.canMoveToTableau(leading, dst)) {
                        int count = pile.getFaceUp().size();
                        performTableauToTableau(src, count, dst, animate);
                        consecutiveStockDraws = 0;
                        return "Moved " + count + " card(s) led by " + leading + " (Col " + (src + 1) + " -> " + (dst + 1) + ").";
                    }
                }
            }
        }
        if (wasteTop.isPresent()) {
            for (int dst = 0; dst < 7; dst++) {
                if (game.canMoveToTableau(wasteTop.get(), dst)) {
                    Card moved = wasteTop.get();
                    performWasteToTableau(dst, animate);
                    consecutiveStockDraws = 0;
                    return "Moved " + moved + " from Waste to Col " + (dst + 1) + ".";
                }
            }
        }
        if (!game.isStockEmpty() || !game.isWasteEmpty()) {
            int cycleLimit = game.getStockSize() + game.getWasteSize() + 1;
            if (consecutiveStockDraws >= cycleLimit) {
                return null;
            }
            performDrawFromStock(animate);
            consecutiveStockDraws++;
            return "Cycled Stock / Waste.";
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // Animated Move Wrappers
    // -------------------------------------------------------------------------

    private void performDrawFromStock(boolean animate) {
        boolean drewCard = !game.isStockEmpty();
        game.drawFromStock();
        if (animate && drewCard && game.peekWaste().isPresent()) {
            animManager.animateCard(
                    game.peekWaste().get(), false,
                    new Point(START_X, TOP_Y),
                    new Point(START_X + COL_STEP_X, TOP_Y),
                    currentAnimDurationMs());
        }
    }

    private void performWasteToFoundation(boolean animate) {
        Card moving = game.peekWaste().orElseThrow(() -> new GameStateException("Waste pile is empty."));
        Point to = getFoundationPoint(moving.suit());
        game.moveWasteToFoundation();
        if (animate) {
            animManager.animateCard(moving, false, new Point(START_X + COL_STEP_X, TOP_Y), to, currentAnimDurationMs());
        }
    }

    private void performWasteToTableau(int targetCol, boolean animate) {
        Card moving = game.peekWaste().orElseThrow(() -> new GameStateException("Waste pile is empty."));
        Point to = getNextTableauCardPoint(targetCol);
        game.moveWasteToTableau(targetCol);
        if (animate) {
            animManager.animateCard(moving, false, new Point(START_X + COL_STEP_X, TOP_Y), to, currentAnimDurationMs());
        }
    }

    private void performTableauToFoundation(int sourceCol, boolean animate) {
        TableauPile pile = game.getTableau().get(sourceCol);
        Card moving = pile.topCard();
        Point from = getTableauCardPoint(sourceCol, pile.getFaceUp().size() - 1);
        Point to = getFoundationPoint(moving.suit());
        game.moveTableauToFoundation(sourceCol);
        if (animate) {
            animManager.animateCard(moving, false, from, to, currentAnimDurationMs());
        }
    }

    private void performTableauToTableau(int sourceCol, int count, int targetCol, boolean animate) {
        TableauPile srcPile = game.getTableau().get(sourceCol);
        List<Card> faceUp = srcPile.getFaceUp();
        int startIdx = faceUp.size() - count;
        List<Card> movingCards = (count > 0 && count <= faceUp.size())
                ? new ArrayList<>(faceUp.subList(startIdx, faceUp.size()))
                : List.of();

        Point dstStart = getNextTableauCardPoint(targetCol);
        List<Point> srcPoints = new ArrayList<>(movingCards.size());
        for (int i = 0; i < movingCards.size(); i++) {
            srcPoints.add(getTableauCardPoint(sourceCol, startIdx + i));
        }

        game.moveTableauToTableau(sourceCol, count, targetCol);

        if (animate && !movingCards.isEmpty()) {
            List<FlightSpec> flights = new ArrayList<>(movingCards.size());
            for (int i = 0; i < movingCards.size(); i++) {
                Point to = new Point(dstStart.x, dstStart.y + i * FACE_UP_OFFSET);
                flights.add(new FlightSpec(movingCards.get(i), false, srcPoints.get(i), to, 0));
            }
            animManager.animateBatch(flights, currentAnimDurationMs());
        }
    }

    private Point getFoundationPoint(Suit suit) {
        Suit[] suits = Suit.values();
        for (int i = 0; i < suits.length; i++) {
            if (suits[i] == suit) {
                return new Point(START_X + (3 + i) * COL_STEP_X, TOP_Y);
            }
        }
        return new Point(START_X + 3 * COL_STEP_X, TOP_Y);
    }

    private Point getTableauCardPoint(int col, int faceUpIdx) {
        TableauPile pile = game.getTableau().get(col);
        int x = START_X + col * COL_STEP_X;
        int y = TABLEAU_Y + pile.getFaceDownCount() * FACE_DOWN_OFFSET + faceUpIdx * FACE_UP_OFFSET;
        return new Point(x, y);
    }

    private Point getNextTableauCardPoint(int col) {
        TableauPile pile = game.getTableau().get(col);
        int x = START_X + col * COL_STEP_X;
        if (pile.isEmpty()) {
            return new Point(x, TABLEAU_Y);
        }
        int y = TABLEAU_Y + pile.getFaceDownCount() * FACE_DOWN_OFFSET + pile.getFaceUp().size() * FACE_UP_OFFSET;
        return new Point(x, y);
    }

    private void clearSelection() {
        wasteSelected = false;
        selectedCol = -1;
        selectedFaceUpIdx = -1;
    }

    private void updateStatus(String actionMsg) {
        statusLabel.setText(String.format(Locale.US,
                "%s  |  Foundations: %d/52  |  Moves: %d  |  Efficiency: %.1f%%  |  Modeled: %d",
                actionMsg, game.getFoundationCardCount(), game.getTotalMoves(),
                game.getMoveEfficiency() * 100.0, completedGames));
    }

    private Card resolveFoundationTopCard(Suit suit) {
        if (game.canMoveToFoundation(new Card(Rank.ACE, suit))) {
            return null;
        }
        for (int i = 1; i < SOLITAIRE_ORDER.length; i++) {
            if (game.canMoveToFoundation(new Card(SOLITAIRE_ORDER[i], suit))) {
                return new Card(SOLITAIRE_ORDER[i - 1], suit);
            }
        }
        return new Card(Rank.KING, suit);
    }

    private Card resolveFoundationCardBelow(Card card) {
        for (int i = 1; i < SOLITAIRE_ORDER.length; i++) {
            if (SOLITAIRE_ORDER[i] == card.rank()) {
                return new Card(SOLITAIRE_ORDER[i - 1], card.suit());
            }
        }
        return null;
    }

    private class BoardCanvas extends JPanel {

        BoardCanvas() {
            setBackground(CardRenderer.TABLE_FELT);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    stopAutoPlay();
                    if (!animManager.isAnimating()) {
                        handleCanvasClick(e.getPoint());
                    }
                }
            });
        }

        private void handleCanvasClick(Point p) {
            try {
                Rectangle stockRect = new Rectangle(START_X, TOP_Y, CardRenderer.CARD_W, CardRenderer.CARD_H);
                if (stockRect.contains(p)) {
                    performDrawFromStock(true);
                    clearSelection();
                    updateStatus("Drew from Stock.");
                    repaint();
                    return;
                }

                Rectangle wasteRect = new Rectangle(START_X + COL_STEP_X, TOP_Y, CardRenderer.CARD_W, CardRenderer.CARD_H);
                if (wasteRect.contains(p)) {
                    if (game.isWasteEmpty()) {
                        return;
                    }
                    if (wasteSelected && game.canMoveToFoundation(game.peekWaste().orElseThrow())) {
                        performWasteToFoundation(true);
                        clearSelection();
                        updateStatus("Moved Waste card to Foundation.");
                    } else {
                        clearSelection();
                        wasteSelected = true;
                        updateStatus("Selected Waste card " + game.peekWaste().orElseThrow() + ".");
                    }
                    repaint();
                    return;
                }

                for (int f = 0; f < 4; f++) {
                    Rectangle fRect = new Rectangle(START_X + (3 + f) * COL_STEP_X, TOP_Y, CardRenderer.CARD_W, CardRenderer.CARD_H);
                    if (fRect.contains(p)) {
                        if (wasteSelected) {
                            performWasteToFoundation(true);
                            clearSelection();
                            updateStatus("Moved Waste card to Foundation.");
                        } else if (selectedCol != -1) {
                            performTableauToFoundation(selectedCol, true);
                            clearSelection();
                            updateStatus("Moved Tableau card to Foundation.");
                        }
                        repaint();
                        return;
                    }
                }

                List<TableauPile> tableau = game.getTableau();
                for (int col = 0; col < 7; col++) {
                    int colX = START_X + col * COL_STEP_X;
                    if (p.x < colX || p.x > colX + CardRenderer.CARD_W || p.y < TABLEAU_Y) {
                        continue;
                    }
                    TableauPile pile = tableau.get(col);
                    if (wasteSelected) {
                        performWasteToTableau(col, true);
                        clearSelection();
                        updateStatus("Moved Waste card to Col " + (col + 1) + ".");
                        repaint();
                        return;
                    }
                    if (selectedCol != -1) {
                        if (selectedCol == col) {
                            clearSelection();
                            updateStatus("Selection cleared.");
                        } else {
                            int count = tableau.get(selectedCol).getFaceUp().size() - selectedFaceUpIdx;
                            performTableauToTableau(selectedCol, count, col, true);
                            clearSelection();
                            updateStatus("Moved stack to Col " + (col + 1) + ".");
                        }
                        repaint();
                        return;
                    }
                    if (!pile.isEmpty()) {
                        int baseY = TABLEAU_Y + pile.getFaceDownCount() * FACE_DOWN_OFFSET;
                        List<Card> faceUp = pile.getFaceUp();
                        for (int idx = faceUp.size() - 1; idx >= 0; idx--) {
                            int cardY = baseY + idx * FACE_UP_OFFSET;
                            Rectangle cardRect = new Rectangle(colX, cardY, CardRenderer.CARD_W, CardRenderer.CARD_H);
                            if (cardRect.contains(p)) {
                                selectedCol = col;
                                selectedFaceUpIdx = idx;
                                updateStatus("Selected " + faceUp.get(idx) + " in Col " + (col + 1) + ".");
                                repaint();
                                return;
                            }
                        }
                    }
                }
            } catch (GameStateException ex) {
                clearSelection();
                updateStatus("Illegal move: " + ex.getMessage());
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (!game.isStockEmpty()) {
                CardRenderer.drawCardBack(g, START_X, TOP_Y);
                g.setColor(Color.WHITE);
                g.drawString(String.valueOf(game.getStockSize()), START_X + 28, TOP_Y + CardRenderer.CARD_H + 16);
            } else {
                CardRenderer.drawEmptySlot(g, START_X, TOP_Y, "RECYCLE", false);
            }

            Optional<Card> wasteTop = game.peekWaste();
            if (wasteTop.isPresent() && !animManager.isCardInFlight(wasteTop.get())) {
                CardRenderer.drawCard(g, wasteTop.get(), START_X + COL_STEP_X, TOP_Y, wasteSelected, false);
            } else {
                CardRenderer.drawEmptySlot(g, START_X + COL_STEP_X, TOP_Y, "WASTE", false);
            }

            Suit[] suits = Suit.values();
            for (int f = 0; f < suits.length; f++) {
                int fx = START_X + (3 + f) * COL_STEP_X;
                Card top = resolveFoundationTopCard(suits[f]);
                if (top != null && animManager.isCardInFlight(top)) {
                    top = resolveFoundationCardBelow(top);
                }
                if (top != null) {
                    CardRenderer.drawCard(g, top, fx, TOP_Y, false, false);
                } else {
                    CardRenderer.drawEmptySlot(g, fx, TOP_Y, suits[f].getSymbol(), false);
                }
            }

            List<TableauPile> tableau = game.getTableau();
            for (int col = 0; col < tableau.size(); col++) {
                int colX = START_X + col * COL_STEP_X;
                TableauPile pile = tableau.get(col);
                if (pile.isEmpty()) {
                    CardRenderer.drawEmptySlot(g, colX, TABLEAU_Y, "K", false);
                    continue;
                }
                int y = TABLEAU_Y;
                for (int d = 0; d < pile.getFaceDownCount(); d++) {
                    CardRenderer.drawCardBack(g, colX, y);
                    y += FACE_DOWN_OFFSET;
                }
                List<Card> faceUp = pile.getFaceUp();
                for (int i = 0; i < faceUp.size(); i++) {
                    Card card = faceUp.get(i);
                    if (!animManager.isCardInFlight(card)) {
                        boolean sel = (col == selectedCol && i >= selectedFaceUpIdx);
                        CardRenderer.drawCard(g, card, colX, y, sel, false);
                    }
                    y += FACE_UP_OFFSET;
                }
            }

            animManager.drawActive(g);
        }
    }
}