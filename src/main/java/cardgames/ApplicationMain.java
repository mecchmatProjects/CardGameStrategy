package cardgames;

import cardgames.analytics.ConsoleReportView;
import cardgames.analytics.CrossFamilyAnalysisController;
import cardgames.poker.PokerAnalyticsEngine;
import cardgames.preferans.PreferansAnalyzer;
import cardgames.solitaire.SolitaireAnalyzer;
import cardgames.ui.InteractiveGameCli;
import cardgames.ui.gui.CardGamesGui;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Main entry point launching the Swing GUI by default, or CLI modes via flags:
 * {@code --cli} for the interactive terminal menu, {@code --report} for batch ASCII output.
 */
public class ApplicationMain {

    public static void main(String[] args) {
        CrossFamilyAnalysisController controller = new CrossFamilyAnalysisController(
                new SolitaireAnalyzer(),
                new PokerAnalyticsEngine(),
                new PreferansAnalyzer()
        );
        ConsoleReportView view = new ConsoleReportView();

        if (args.length > 0 && "--report".equalsIgnoreCase(args[0])) {
            var report = controller.generateComparativeReport(200, 2026L);
            System.out.println(view.renderReport(report, controller));
            return;
        }

        boolean forceCli = args.length > 0 && "--cli".equalsIgnoreCase(args[0]);
        if (forceCli || GraphicsEnvironment.isHeadless()) {
            try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
                InteractiveGameCli cli = new InteractiveGameCli(scanner, controller, view);
                cli.start();
            }
            return;
        }

        SwingUtilities.invokeLater(() -> {
            CardGamesGui gui = new CardGamesGui(controller);
            gui.setVisible(true);
        });
    }
}