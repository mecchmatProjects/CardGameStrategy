package cardgames.ui.gui;

import cardgames.analytics.CrossFamilyAnalysisController;

import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import java.awt.Dimension;

/**
 * Main Swing desktop window hosting interactive and auto-simulated tabs for
 * Klondike Solitaire, Texas Hold'em Poker, Classic Preferans, and Cross-Family Analytics.
 */
public class CardGamesGui extends JFrame {

    public CardGamesGui(CrossFamilyAnalysisController analyticsController) {
        super("Card Games System — Visual Simulator & Analytics");
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Fall back to default Swing Metal look-and-feel
        }

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Klondike Solitaire", new SolitaireGuiPanel());
        tabs.addTab("Texas Hold'em Poker", new PokerGuiPanel());
        tabs.addTab("Classic Preferans", new PreferansGuiPanel());
        tabs.addTab("Cross-Family Analytics", new AnalyticsGuiPanel(analyticsController));

        setContentPane(tabs);
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(840, 620));
        setSize(960, 700);
        setLocationRelativeTo(null);
    }
}