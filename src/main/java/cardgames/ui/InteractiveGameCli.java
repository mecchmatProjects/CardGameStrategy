package cardgames.ui;

import cardgames.analytics.ConsoleReportView;
import cardgames.analytics.CrossFamilyAnalysisController;
import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Hand;
import cardgames.core.domain.Rank;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;
import cardgames.poker.EvaluatedHand;
import cardgames.poker.PokerAnalyticsEngine;
import cardgames.poker.PokerHandEvaluator;
import cardgames.poker.TexasHoldemEngine;
import cardgames.preferans.PreferansContract;
import cardgames.preferans.PreferansGameEngine;
import cardgames.solitaire.KlondikeGame;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Scanner;

/**
 * Interactive command-line interface allowing users to run cross-family analytics
 * or play interactive sessions of Klondike Solitaire, Texas Hold'em, and Preferans.
 */
public class InteractiveGameCli {

    private final Scanner scanner;
    private final CrossFamilyAnalysisController analyticsController;
    private final ConsoleReportView reportView;
    private final Random random;

    /**
     * Constructs the interactive CLI controller.
     *
     * @param scanner             input stream reader
     * @param analyticsController controller for cross-family comparative reports
     * @param reportView          view renderer for tabular analytics output
     */
    public InteractiveGameCli(
            Scanner scanner,
            CrossFamilyAnalysisController analyticsController,
            ConsoleReportView reportView
    ) {
        this(scanner, analyticsController, reportView, new Random());
    }

    /**
     * Constructs the interactive CLI controller with a custom PRNG for reproducible sessions.
     *
     * @param scanner             input stream reader
     * @param analyticsController controller for cross-family comparative reports
     * @param reportView          view renderer for tabular analytics output
     * @param random              PRNG instance used for shuffling and bot decisions
     */
    public InteractiveGameCli(
            Scanner scanner,
            CrossFamilyAnalysisController analyticsController,
            ConsoleReportView reportView,
            Random random
    ) {
        this.scanner = Objects.requireNonNull(scanner, "Scanner must not be null");
        this.analyticsController = Objects.requireNonNull(analyticsController, "Controller must not be null");
        this.reportView = Objects.requireNonNull(reportView, "ReportView must not be null");
        this.random = Objects.requireNonNull(random, "Random must not be null");
    }

    /**
     * Starts the main interactive menu loop until the user chooses to exit.
     */
    public void start() {
        boolean running = true;
        while (running) {
            printMainMenu();
            String choice = readLine();
            switch (choice) {
                case "1" -> runAnalyticsReport();
                case "2" -> playKlondikeSolitaire();
                case "3" -> playTexasHoldem();
                case "4" -> playPreferans();
                case "0", "q", "exit" -> {
                    System.out.println("Exiting Card Games System.");
                    running = false;
                }
                default -> System.out.println("Invalid option. Enter 1, 2, 3, 4, or 0.");
            }
        }
    }

    private void printMainMenu() {
        System.out.println("\n==========================================");
        System.out.println("       CARD GAMES SYSTEM - MAIN MENU      ");
        System.out.println("==========================================");
        System.out.println("1. Run Cross-Family Comparative Analytics");
        System.out.println("2. Play Klondike Solitaire");
        System.out.println("3. Play Texas Hold'em Poker (Heads-Up)");
        System.out.println("4. Play Classic Preferans (3-Player)");
        System.out.println("0. Exit");
        System.out.print("Select an option: ");
    }

    private void runAnalyticsReport() {
        var report = analyticsController.generateComparativeReport(200, 2026L);
        System.out.println("\n" + reportView.renderReport(report, analyticsController));
    }

    // -------------------------------------------------------------------------
    // 1. Klondike Solitaire Interactive Loop
    // -------------------------------------------------------------------------

    private void playKlondikeSolitaire() {
        Deck deck = Deck.createStandard52Deck();
        deck.shuffle(random);
        KlondikeGame game = new KlondikeGame(deck);

        System.out.println("\n--- KLONDIKE SOLITAIRE ---");
        System.out.println("Commands: [d] draw | [wf] waste->foundation | [wt <col>] waste->col (1-7)");
        System.out.println("          [tf <col>] col->foundation | [tt <src> <cnt> <dst>] move stack | [q] quit");

        while (!game.isGameWon()) {
            renderKlondikeBoard(game);
            System.out.print("Solitaire > ");
            String input = readLine();
            if (input.equalsIgnoreCase("q")) {
                break;
            }
            try {
                handleSolitaireCommand(game, input);
            } catch (GameStateException | NumberFormatException e) {
                System.out.println("Rule/Input error: " + e.getMessage());
            }
        }

        if (game.isGameWon()) {
            System.out.println("\nCongratulations! You completed all 4 foundations!");
        }
        System.out.printf(Locale.US,
                "Session Summary -> Foundations: %d/52 | Total Moves: %d | Productive: %d | Efficiency: %.1f%%%n",
                game.getFoundationCardCount(),
                game.getTotalMoves(),
                game.getProductiveMoves(),
                game.getMoveEfficiency() * 100.0);
    }

    private void handleSolitaireCommand(KlondikeGame game, String input) {
        String[] parts = input.trim().toLowerCase(Locale.ROOT).split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return;
        }
        switch (parts[0]) {
            case "d" -> game.drawFromStock();
            case "wf" -> game.moveWasteToFoundation();
            case "wt" -> {
                requireArgCount(parts, 2, "Usage: wt <col 1-7>");
                game.moveWasteToTableau(parseColumn(parts[1]));
            }
            case "tf" -> {
                requireArgCount(parts, 2, "Usage: tf <col 1-7>");
                game.moveTableauToFoundation(parseColumn(parts[1]));
            }
            case "tt" -> {
                requireArgCount(parts, 4, "Usage: tt <src 1-7> <count> <dst 1-7>");
                int src = parseColumn(parts[1]);
                int count = Integer.parseInt(parts[2]);
                int dst = parseColumn(parts[3]);
                game.moveTableauToTableau(src, count, dst);
            }
            default -> System.out.println("Unknown command: " + parts[0]);
        }
    }

    private void renderKlondikeBoard(KlondikeGame game) {
        System.out.println("\n------------------------------------------------------------");
        String wasteDisplay = game.peekWaste().map(Card::toString).orElse("--");
        System.out.printf("Stock: %d | Waste: %s (%d) | Foundations: %d/52 | Legal Moves: %d%n",
                game.getStockSize(), wasteDisplay, game.getWasteSize(),
                game.getFoundationCardCount(), game.countAvailableLegalMoves());

        StringBuilder foundationsLine = new StringBuilder("Foundation Tops: ");
        for (Suit suit : Suit.values()) {
            foundationsLine.append(suit.getSymbol()).append(":")
                    .append(resolveFoundationTopLabel(game, suit)).append("  ");
        }
        System.out.println(foundationsLine);

        List<KlondikeGame.TableauPile> tableau = game.getTableau();
        for (int i = 0; i < tableau.size(); i++) {
            KlondikeGame.TableauPile pile = tableau.get(i);
            System.out.printf("Col %d [%d hidden]: %s%n",
                    i + 1, pile.getFaceDownCount(), pile.getFaceUp());
        }
    }

    private String resolveFoundationTopLabel(KlondikeGame game, Suit suit) {
        Rank[] ranks = Rank.values();
        // Ace is checked first; if Ace can move, pile is empty
        if (game.canMoveToFoundation(new Card(Rank.ACE, suit))) {
            return "--";
        }
        for (int i = 1; i < ranks.length; i++) {
            if (game.canMoveToFoundation(new Card(ranks[i], suit))) {
                return ranks[i - 1].getLabel();
            }
        }
        return Rank.KING.getLabel();
    }

    private int parseColumn(String token) {
        int col = Integer.parseInt(token) - 1;
        if (col < 0 || col >= 7) {
            throw new GameStateException("Column must be between 1 and 7.");
        }
        return col;
    }

    // -------------------------------------------------------------------------
    // 2. Texas Hold'em Poker Interactive Loop
    // -------------------------------------------------------------------------

    private void playTexasHoldem() {
        Deck deck = Deck.createStandard52Deck();
        deck.shuffle(random);

        var hero = new TexasHoldemEngine.PokerPlayer("You", 1000);
        var bot = new TexasHoldemEngine.PokerPlayer("Bot", 1000);
        TexasHoldemEngine engine = new TexasHoldemEngine(deck, List.of(hero, bot));
        PokerHandEvaluator evaluator = new PokerHandEvaluator();
        PokerAnalyticsEngine analytics = new PokerAnalyticsEngine();

        System.out.println("\n--- TEXAS HOLD'EM POKER (HEADS-UP) ---");
        // Post initial 20-chip blinds
        engine.placeBet("You", 20);
        engine.placeBet("Bot", 20);

        while (engine.getCurrentStage() != TexasHoldemEngine.Stage.SHOWDOWN
                && engine.getActivePlayers().size() > 1) {

            System.out.println("\n------------------------------------------------------------");
            System.out.printf("Stage: %s | Pot: %d | Your Chips: %d | Bot Chips: %d%n",
                    engine.getCurrentStage(), engine.getPot(), hero.getChips(), bot.getChips());
            System.out.println("Board     : " + engine.getCommunityCards());
            System.out.println("Your Hand : " + hero.getHand().getCards());

            if (engine.getCommunityCards().size() >= 3) {
                List<Card> combined = new ArrayList<>(engine.getCommunityCards());
                combined.addAll(hero.getHand().getCards());
                EvaluatedHand currentBest = evaluator.evaluateBestHand(combined);
                System.out.println("Best Hand : " + currentBest.category().getLabel());
            }

            System.out.print("Action ([c] check, [b <amt>] bet, [e] equity hint, [f] fold): ");
            String[] parts = readLine().trim().toLowerCase(Locale.ROOT).split("\\s+");
            if (parts.length == 0 || parts[0].isEmpty()) {
                continue;
            }

            try {
                switch (parts[0]) {
                    case "c" -> {
                        System.out.println("You check. Bot checks.");
                        engine.advanceStage();
                    }
                    case "b" -> {
                        requireArgCount(parts, 2, "Usage: b <amount>");
                        int bet = Integer.parseInt(parts[1]);
                        if (bet <= 0) {
                            throw new GameStateException("Bet must be positive.");
                        }
                        int actualBet = Math.min(bet, Math.min(hero.getChips(), bot.getChips()));
                        engine.placeBet("You", actualBet);
                        if (actualBet > 250 && random.nextDouble() < 0.35) {
                            System.out.println("Bot folds to your large bet!");
                            engine.fold("Bot");
                        } else {
                            engine.placeBet("Bot", actualBet);
                            System.out.println("Bot calls " + actualBet + ".");
                            engine.advanceStage();
                        }
                    }
                    case "e" -> {
                        double equity = analytics.calculateMonteCarloEquity(
                                hero.getHand().getCards(), engine.getCommunityCards(), 1, 500, 42L);
                        System.out.printf(Locale.US, "Estimated Heads-Up Equity: %.1f%%%n", equity * 100.0);
                    }
                    case "f" -> {
                        engine.fold("You");
                        System.out.println("You folded.");
                    }
                    default -> System.out.println("Unknown action. Use c, b <amt>, e, or f.");
                }
            } catch (GameStateException | NumberFormatException e) {
                System.out.println("Invalid action: " + e.getMessage());
            }
        }

        List<TexasHoldemEngine.PokerPlayer> winners = engine.resolveShowdown();
        System.out.println("\n=== SHOWDOWN ===");
        System.out.println("Final Board : " + engine.getCommunityCards());
        System.out.println("Your Hand   : " + hero.getHand().getCards());
        System.out.println("Bot Hand    : " + bot.getHand().getCards());
        if (engine.getCommunityCards().size() == 5 && engine.getActivePlayers().size() > 1) {
            List<Card> heroSeven = new ArrayList<>(engine.getCommunityCards());
            heroSeven.addAll(hero.getHand().getCards());
            List<Card> botSeven = new ArrayList<>(engine.getCommunityCards());
            botSeven.addAll(bot.getHand().getCards());
            System.out.println("Your Rank   : " + evaluator.evaluateBestHand(heroSeven).category().getLabel());
            System.out.println("Bot Rank    : " + evaluator.evaluateBestHand(botSeven).category().getLabel());
        }
        String winnerNames = String.join(", ", winners.stream().map(TexasHoldemEngine.PokerPlayer::getId).toList());
        System.out.printf("Winner(s): %s | Final Stacks -> You: %d, Bot: %d%n",
                winnerNames, hero.getChips(), bot.getChips());
    }

    // -------------------------------------------------------------------------
    // 3. Classic Preferans Interactive Loop
    // -------------------------------------------------------------------------

    private void playPreferans() {
        Deck deck = Deck.createPreferans32Deck();
        deck.shuffle(random);

        var human = new PreferansGameEngine.PreferansPlayer("You");
        var eastBot = new PreferansGameEngine.PreferansPlayer("East Bot");
        var westBot = new PreferansGameEngine.PreferansPlayer("West Bot");
        List<PreferansGameEngine.PreferansPlayer> players = List.of(human, eastBot, westBot);

        PreferansGameEngine engine = new PreferansGameEngine(deck, players);
        human.getHand().sort();

        System.out.println("\n--- CLASSIC PREFERANS (3-PLAYER) ---");
        System.out.println("Your Dealt Hand: " + formatIndexedCards(human.getHand().getCards()));

        PreferansContract chosenContract = promptPreferansContract();
        engine.submitBid(0, chosenContract);
        System.out.println("Contract set to " + chosenContract + " (Trump: "
                + (chosenContract.getTrumpSuit() == null ? "NONE" : chosenContract.getTrumpSuit()) + ")");

        System.out.println("Widow cards revealed: " + engine.getWidow());
        List<Card> combinedPool = new ArrayList<>(human.getHand().getCards());
        combinedPool.addAll(engine.getWidow());
        combinedPool.sort(Comparator.naturalOrder());

        while (!engine.getWidow().isEmpty()) {
            System.out.println("Choose 2 distinct card numbers to discard from 12 cards:");
            System.out.println(formatIndexedCards(combinedPool));
            System.out.print("Discard two indices (e.g. '1 2'): ");
            String[] tokens = readLine().trim().split("\\s+");
            try {
                requireArgCount(tokens, 2, "Enter two space-separated indices.");
                int idx1 = Integer.parseInt(tokens[0]) - 1;
                int idx2 = Integer.parseInt(tokens[1]) - 1;
                if (idx1 < 0 || idx1 >= combinedPool.size() || idx2 < 0 || idx2 >= combinedPool.size()) {
                    throw new GameStateException("Card indices must be between 1 and " + combinedPool.size());
                }
                engine.claimWidowAndDiscard(combinedPool.get(idx1), combinedPool.get(idx2));
            } catch (GameStateException | NumberFormatException e) {
                System.out.println("Discard error: " + e.getMessage());
            }
        }

        human.getHand().sort();
        int leaderIndex = 0;
        Suit trumpSuit = chosenContract.getTrumpSuit();

        for (int trick = 1; trick <= 10; trick++) {
            System.out.printf("%n--- Trick %d/10 (Leader: %s) ---%n", trick, players.get(leaderIndex).getId());
            Card[] played = new Card[3];
            Suit ledSuit = null;

            for (int offset = 0; offset < 3; offset++) {
                int pIdx = (leaderIndex + offset) % 3;
                PreferansGameEngine.PreferansPlayer currentPlayer = players.get(pIdx);
                Hand hand = currentPlayer.getHand();
                final Suit activeLed = ledSuit;

                Card selected;
                if (pIdx == 0) {
                    selected = promptHumanPreferansCard(engine, hand, activeLed, trumpSuit);
                } else {
                    List<Card> legal = hand.getCards().stream()
                            .filter(c -> engine.isValidPlay(hand, c, activeLed, trumpSuit))
                            .toList();
                    selected = legal.stream().max(Comparator.naturalOrder()).orElseThrow();
                    System.out.println(currentPlayer.getId() + " plays " + selected);
                }

                played[offset] = selected;
                if (offset == 0) {
                    ledSuit = selected.suit();
                }
            }

            leaderIndex = engine.playTrick(leaderIndex, played[0], played[1], played[2]);
            System.out.println("Trick winner: " + players.get(leaderIndex).getId());
        }

        engine.scoreDeal();
        System.out.println("\n=== PREFERANS DEAL SCOREBOARD ===");
        for (PreferansGameEngine.PreferansPlayer p : players) {
            System.out.printf("%-10s | Tricks: %2d | Pool: %3d | Mountain: %3d | Whist: %3d%n",
                    p.getId(), p.getTricksWon(), p.getPoolPoints(), p.getMountainPoints(), p.getWhistPoints());
        }
    }

    private PreferansContract promptPreferansContract() {
        PreferansContract[] options = {
                PreferansContract.SIX_SPADES,
                PreferansContract.SIX_CLUBS,
                PreferansContract.SIX_DIAMONDS,
                PreferansContract.SIX_HEARTS,
                PreferansContract.SIX_NO_TRUMP,
                PreferansContract.SEVEN_SPADES,
                PreferansContract.MISERE
        };
        System.out.println("Available Contracts:");
        for (int i = 0; i < options.length; i++) {
            System.out.printf("  %d. %s (Tricks: %d, Value: %d)%n",
                    i + 1, options[i], options[i].getRequiredTricks(), options[i].getBasePoolValue());
        }
        while (true) {
            System.out.print("Choose contract (1-" + options.length + "): ");
            try {
                int idx = Integer.parseInt(readLine()) - 1;
                if (idx >= 0 && idx < options.length) {
                    return options[idx];
                }
            } catch (NumberFormatException ignored) {
                // Re-prompt on non-numeric input
            }
            System.out.println("Invalid selection.");
        }
    }

    private Card promptHumanPreferansCard(
            PreferansGameEngine engine,
            Hand hand,
            Suit ledSuit,
            Suit trumpSuit
    ) {
        List<Card> cards = hand.getCards();
        StringBuilder sb = new StringBuilder("Your Hand: ");
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            boolean legal = engine.isValidPlay(hand, c, ledSuit, trumpSuit);
            sb.append(String.format("[%d:%s%s] ", i + 1, c, legal ? "*" : ""));
        }
        System.out.println(sb + "(* = legal)");

        while (true) {
            System.out.print("Play card number (1-" + cards.size() + "): ");
            try {
                int idx = Integer.parseInt(readLine()) - 1;
                if (idx >= 0 && idx < cards.size()) {
                    Card candidate = cards.get(idx);
                    if (engine.isValidPlay(hand, candidate, ledSuit, trumpSuit)) {
                        return candidate;
                    }
                    System.out.println("Illegal play: you must follow led suit or play trump if void.");
                }
            } catch (NumberFormatException ignored) {
                // Re-prompt on invalid input
            }
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private String formatIndexedCards(List<Card> cards) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cards.size(); i++) {
            sb.append(String.format("[%d:%s] ", i + 1, cards.get(i)));
        }
        return sb.toString().trim();
    }

    private void requireArgCount(String[] parts, int expected, String message) {
        if (parts.length != expected) {
            throw new GameStateException(message);
        }
    }

    private String readLine() {
        if (!scanner.hasNextLine()) {
            return "0";
        }
        return scanner.nextLine().trim();
    }
}