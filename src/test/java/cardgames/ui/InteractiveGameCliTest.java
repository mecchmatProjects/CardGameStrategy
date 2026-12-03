package cardgames.ui;

import cardgames.analytics.ConsoleReportView;
import cardgames.analytics.CrossFamilyAnalysisController;
import cardgames.poker.PokerAnalyticsEngine;
import cardgames.preferans.PreferansAnalyzer;
import cardgames.solitaire.SolitaireAnalyzer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertTrue;

class InteractiveGameCliTest {

    @Test
    @DisplayName("InteractiveGameCli executes comparative analytics report and exits cleanly on menu input")
    void testMenuReportAndExit() {
        String simulatedInput = "1\n0\n";
        Scanner scanner = new Scanner(new ByteArrayInputStream(simulatedInput.getBytes(StandardCharsets.UTF_8)));

        CrossFamilyAnalysisController controller = new CrossFamilyAnalysisController(
                new SolitaireAnalyzer(),
                new PokerAnalyticsEngine(),
                new PreferansAnalyzer()
        );
        ConsoleReportView view = new ConsoleReportView();

        PrintStream originalOut = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
        try {
            InteractiveGameCli cli = new InteractiveGameCli(scanner, controller, view, new Random(42L));
            cli.start();
        } finally {
            System.setOut(originalOut);
        }

        String output = captured.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("CARD GAMES SYSTEM - MAIN MENU"));
        assertTrue(output.contains("CROSS-FAMILY COMPARATIVE ANALYTICS REPORT"));
        assertTrue(output.contains("Exiting Card Games System."));
    }
}