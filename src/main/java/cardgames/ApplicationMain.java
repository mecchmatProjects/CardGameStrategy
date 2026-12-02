package cardgames;

import cardgames.analytics.ConsoleReportView;
import cardgames.analytics.CrossFamilyAnalysisController;
import cardgames.poker.PokerAnalyticsEngine;
import cardgames.preferans.PreferansAnalyzer;
import cardgames.solitaire.SolitaireAnalyzer;
import cardgames.ui.InteractiveGameCli;

import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Main entry point launching either the interactive CLI game/analytics menu
 * or direct batch report output when invoked with {@code --report}.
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

        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            InteractiveGameCli cli = new InteractiveGameCli(scanner, controller, view);
            cli.start();
        }
    }
}