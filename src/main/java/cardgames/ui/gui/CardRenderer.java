package cardgames.ui.gui;

import cardgames.core.domain.Card;
import cardgames.core.domain.Suit;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Stroke;

/**
 * Utility for rendering playing cards, card backs, and empty table slots using Graphics2D.
 */
public final class CardRenderer {

    public static final int CARD_W = 72;
    public static final int CARD_H = 100;
    public static final Color TABLE_FELT = new Color(27, 94, 32);

    private static final int ARC = 10;
    private static final Color RED_SUIT = new Color(198, 40, 40);
    private static final Color BLACK_SUIT = new Color(33, 33, 33);
    private static final Color BACK_BLUE = new Color(21, 101, 192);
    private static final Color BACK_PATTERN = new Color(66, 165, 245);
    private static final Color SELECT_YELLOW = new Color(255, 213, 79);
    private static final Color LEGAL_GREEN = new Color(105, 240, 174);
    private static final Color SHADOW = new Color(0, 0, 0, 70);

    private static final Font CORNER_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 14);
    private static final Font CENTER_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 30);
    private static final Font SLOT_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 13);

    private CardRenderer() {
    }

    /**
     * Draws a face-up playing card with optional selection or legal-move highlight border.
     *
     * @param g         graphics context
     * @param card      card to draw
     * @param x         top-left x coordinate
     * @param y         top-left y coordinate
     * @param selected  true to highlight with a yellow selection border
     * @param legalHint true to highlight with a green legal-play border
     */
    public static void drawCard(Graphics2D g, Card card, int x, int y, boolean selected, boolean legalHint) {
        g.setColor(SHADOW);
        g.fillRoundRect(x + 3, y + 3, CARD_W, CARD_H, ARC, ARC);

        g.setColor(Color.WHITE);
        g.fillRoundRect(x, y, CARD_W, CARD_H, ARC, ARC);

        Stroke oldStroke = g.getStroke();
        if (selected) {
            g.setColor(SELECT_YELLOW);
            g.setStroke(new BasicStroke(3.0f));
        } else if (legalHint) {
            g.setColor(LEGAL_GREEN);
            g.setStroke(new BasicStroke(2.5f));
        } else {
            g.setColor(new Color(90, 90, 90));
            g.setStroke(new BasicStroke(1.2f));
        }
        g.drawRoundRect(x, y, CARD_W, CARD_H, ARC, ARC);
        g.setStroke(oldStroke);

        Color ink = card.suit().getColor() == Suit.Color.RED ? RED_SUIT : BLACK_SUIT;
        g.setColor(ink);

        String corner = card.rank().getLabel() + card.suit().getSymbol();
        g.setFont(CORNER_FONT);
        g.drawString(corner, x + 7, y + 18);

        g.setFont(CENTER_FONT);
        FontMetrics fm = g.getFontMetrics();
        String sym = card.suit().getSymbol();
        int symX = x + (CARD_W - fm.stringWidth(sym)) / 2;
        int symY = y + (CARD_H + fm.getAscent()) / 2 - 4;
        g.drawString(sym, symX, symY);

        g.setFont(CORNER_FONT);
        FontMetrics cornerFm = g.getFontMetrics();
        g.drawString(corner, x + CARD_W - cornerFm.stringWidth(corner) - 6, y + CARD_H - 8);
    }

    /**
     * Draws a face-down playing card back.
     *
     * @param g graphics context
     * @param x top-left x coordinate
     * @param y top-left y coordinate
     */
    public static void drawCardBack(Graphics2D g, int x, int y) {
        g.setColor(SHADOW);
        g.fillRoundRect(x + 3, y + 3, CARD_W, CARD_H, ARC, ARC);

        g.setColor(Color.WHITE);
        g.fillRoundRect(x, y, CARD_W, CARD_H, ARC, ARC);

        g.setColor(BACK_BLUE);
        g.fillRoundRect(x + 5, y + 5, CARD_W - 10, CARD_H - 10, 6, 6);

        g.setColor(BACK_PATTERN);
        g.drawRoundRect(x + 9, y + 9, CARD_W - 18, CARD_H - 18, 4, 4);
        g.drawLine(x + 12, y + 12, x + CARD_W - 12, y + CARD_H - 12);
        g.drawLine(x + CARD_W - 12, y + 12, x + 12, y + CARD_H - 12);

        g.setColor(new Color(80, 80, 80));
        g.drawRoundRect(x, y, CARD_W, CARD_H, ARC, ARC);
    }

    /**
     * Draws an empty dashed card slot with a centered label.
     *
     * @param g           graphics context
     * @param x           top-left x coordinate
     * @param y           top-left y coordinate
     * @param label       centered placeholder label
     * @param highlighted true to emphasize the border
     */
    public static void drawEmptySlot(Graphics2D g, int x, int y, String label, boolean highlighted) {
        g.setColor(new Color(0, 0, 0, 45));
        g.fillRoundRect(x, y, CARD_W, CARD_H, ARC, ARC);

        Stroke oldStroke = g.getStroke();
        float[] dash = {5f, 5f};
        g.setStroke(new BasicStroke(highlighted ? 2.5f : 1.5f, BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER, 10f, dash, 0f));
        g.setColor(highlighted ? SELECT_YELLOW : new Color(255, 255, 255, 140));
        g.drawRoundRect(x, y, CARD_W, CARD_H, ARC, ARC);
        g.setStroke(oldStroke);

        g.setFont(SLOT_FONT);
        g.setColor(new Color(255, 255, 255, 180));
        FontMetrics fm = g.getFontMetrics();
        int lx = x + (CARD_W - fm.stringWidth(label)) / 2;
        int ly = y + (CARD_H + fm.getAscent()) / 2 - 2;
        g.drawString(label, lx, ly);
    }
}