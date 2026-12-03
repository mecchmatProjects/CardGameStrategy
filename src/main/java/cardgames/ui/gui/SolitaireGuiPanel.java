package cardgames.ui.gui;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Rank;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;
import cardgames.solitaire.KlondikeGame;
import cardgames.solitaire.KlondikeGame.TableauPile;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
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
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;

/**
 * Graphical Klondike Solitaire view with both click-to-move manual play
 * and Timer-driven animated greedy auto-simulation.
 */
public class SolitaireGuiPanel extends JPanel {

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
    private final JLabel statusLabel = new JLabel("Click Stock/Cards to play, or press Run Auto-Play.");
    private final JButton autoPlayButton = new JButton("Run Auto-Play");
    private final Timer autoTimer;
    private final BoardCanvas canvas;

    private KlondikeGame game;
    private boolean wasteSelected = false;
    private int selectedCol = -1;
    private int selectedFaceUpIdx = -1;
    private int consecutiveStockDraws = 0;

    public SolitaireGuiPanel() {
        super(new BorderLayout());
        this.canvas = new BoardCanvas();
        this.autoTimer = new Timer(350, e -> performAutoStep());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton newDealBtn = new JButton("New Deal");
        JButton stepBtn = new JButton("Step 1 Move");
        JSlider speedSlider = new JSlider(80, 900, 350);
        speedSlider.setInverted(true);
        speedSlider.setToolTipText("Simulation Speed");

        newDealBtn.addActionListener(e -> startNewDeal());
        stepBtn.addActionListener(e -> {
            stopAutoPlay();
            performAutoStep();
        });
        autoPlayButton.addActionListener(e -> toggleAutoPlay());
        speedSlider.addChangeListener(e -> autoTimer.setDelay(speedSlider.getValue()));

        controls.add(newDealBtn);
        controls.add(autoPlayButton);
        controls.add(stepBtn);
        controls.add(new JLabel("Speed:"));
        controls.add(speedSlider);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT));
        footer.add(statusLabel);

        add(controls, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        startNewDeal();
    }

    private void startNewDeal() {
        stopAutoPlay();
        Deck deck = Deck.createStandard52Deck();
        deck.shuffle(random);
        game = new KlondikeGame(deck);
        clearSelection();
        consecutiveStockDraws = 0;
        updateStatus("New Klondike deal ready.");
        canvas.repaint();
    }

    private void toggleAutoPlay() {
        if (autoTimer.isRunning()) {
            stopAutoPlay();
        } else {
            clearSelection();
            autoPlayButton.setText("Pause Auto-Play");
            autoTimer.start();
        }
    }

    private void stopAutoPlay() {
        autoTimer.stop();
        autoPlayButton.setText("Run Auto-Play");
    }

    private void performAutoStep() {
        if (game.isGameWon()) {
            stopAutoPlay();
            updateStatus("Solitaire solved! All 52 cards moved to foundations.");
            canvas.repaint();
            return;
        }
        String moveDesc = executeGreedyStep();
        if (moveDesc == null) {
            stopAutoPlay();
            updateStatus("Auto-play stopped: no productive moves remaining.");
        } else {
            updateStatus("Auto: " + moveDesc);
        }
        canvas.repaint();
    }

    private String executeGreedyStep() {
        for (int col = 0; col < 7; col++) {
            TableauPile pile = game.getTableau().get(col);
            if (!pile.isEmpty() && game.canMoveToFoundation(pile.topCard())) {
                Card moved = pile.topCard();
                game.moveTableauToFoundation(col);
                consecutiveStockDraws = 0;
                return "Moved " + moved + " from Col " + (col + 1) + " to Foundation.";
            }
        }
        Optional<Card> wasteTop = game.peekWaste();
        if (wasteTop.isPresent() && game.canMoveToFoundation(wasteTop.get())) {
            Card moved = wasteTop.get();
            game.moveWasteToFoundation();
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
                        game.moveTableauToTableau(src, count, dst);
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
                    game.moveWasteToTableau(dst);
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
            game.drawFromStock();
            consecutiveStockDraws++;
            return "Cycled Stock / Waste.";
        }
        return null;
    }

    private void clearSelection() {
        wasteSelected = false;
        selectedCol = -1;
        selectedFaceUpIdx = -1;
    }

    private void updateStatus(String actionMsg) {
        statusLabel.setText(String.format(Locale.US,
                "%s  |  Foundations: %d/52  |  Moves: %d  |  Efficiency: %.1f%%",
                actionMsg, game.getFoundationCardCount(), game.getTotalMoves(),
                game.getMoveEfficiency() * 100.0));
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

    private class BoardCanvas extends JPanel {

        BoardCanvas() {
            setBackground(CardRenderer.TABLE_FELT);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    stopAutoPlay();
                    handleCanvasClick(e.getPoint());
                }
            });
        }

        private void handleCanvasClick(Point p) {
            try {
                // 1. Stock click
                Rectangle stockRect = new Rectangle(START_X, TOP_Y, CardRenderer.CARD_W, CardRenderer.CARD_H);
                if (stockRect.contains(p)) {
                    game.drawFromStock();
                    clearSelection();
                    updateStatus("Drew from Stock.");
                    repaint();
                    return;
                }

                // 2. Waste click
                Rectangle wasteRect = new Rectangle(START_X + COL_STEP_X, TOP_Y, CardRenderer.CARD_W, CardRenderer.CARD_H);
                if (wasteRect.contains(p)) {
                    if (game.isWasteEmpty()) {
                        return;
                    }
                    if (wasteSelected && game.canMoveToFoundation(game.peekWaste().orElseThrow())) {
                        game.moveWasteToFoundation();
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

                // 3. Foundation clicks
                for (int f = 0; f < 4; f++) {
                    Rectangle fRect = new Rectangle(START_X + (3 + f) * COL_STEP_X, TOP_Y, CardRenderer.CARD_W, CardRenderer.CARD_H);
                    if (fRect.contains(p)) {
                        if (wasteSelected) {
                            game.moveWasteToFoundation();
                            clearSelection();
                            updateStatus("Moved Waste card to Foundation.");
                        } else if (selectedCol != -1) {
                            game.moveTableauToFoundation(selectedCol);
                            clearSelection();
                            updateStatus("Moved Tableau card to Foundation.");
                        }
                        repaint();
                        return;
                    }
                }

                // 4. Tableau column clicks
                List<TableauPile> tableau = game.getTableau();
                for (int col = 0; col < 7; col++) {
                    int colX = START_X + col * COL_STEP_X;
                    if (p.x < colX || p.x > colX + CardRenderer.CARD_W || p.y < TABLEAU_Y) {
                        continue;
                    }
                    TableauPile pile = tableau.get(col);
                    if (wasteSelected) {
                        game.moveWasteToTableau(col);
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
                            game.moveTableauToTableau(selectedCol, count, col);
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

            // Stock
            if (!game.isStockEmpty()) {
                CardRenderer.drawCardBack(g, START_X, TOP_Y);
                g.setColor(Color.WHITE);
                g.drawString(String.valueOf(game.getStockSize()), START_X + 28, TOP_Y + CardRenderer.CARD_H + 16);
            } else {
                CardRenderer.drawEmptySlot(g, START_X, TOP_Y, "RECYCLE", false);
            }

            // Waste
            Optional<Card> wasteTop = game.peekWaste();
            if (wasteTop.isPresent()) {
                CardRenderer.drawCard(g, wasteTop.get(), START_X + COL_STEP_X, TOP_Y, wasteSelected, false);
            } else {
                CardRenderer.drawEmptySlot(g, START_X + COL_STEP_X, TOP_Y, "WASTE", false);
            }

            // Foundations
            Suit[] suits = Suit.values();
            for (int f = 0; f < suits.length; f++) {
                int fx = START_X + (3 + f) * COL_STEP_X;
                Card top = resolveFoundationTopCard(suits[f]);
                if (top != null) {
                    CardRenderer.drawCard(g, top, fx, TOP_Y, false, false);
                } else {
                    CardRenderer.drawEmptySlot(g, fx, TOP_Y, suits[f].getSymbol(), false);
                }
            }

            // 7 Tableau columns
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
                    boolean sel = (col == selectedCol && i >= selectedFaceUpIdx);
                    CardRenderer.drawCard(g, faceUp.get(i), colX, y, sel, false);
                    y += FACE_UP_OFFSET;
                }
            }
        }
    }
}