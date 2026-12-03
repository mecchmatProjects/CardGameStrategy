package cardgames.poker;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Hand;
import cardgames.core.domain.Player;
import cardgames.core.exception.GameStateException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Stateful Texas Hold'em Poker game engine managing hole cards, community board
 * progression (Pre-Flop, Flop, Turn, River, Showdown), pot betting, and winner resolution.
 */
public class TexasHoldemEngine {

    /**
     * Texas Hold'em progression streets.
     */
    public enum Stage {
        PRE_FLOP, FLOP, TURN, RIVER, SHOWDOWN
    }

    /**
     * Concrete Poker player implementation.
     */
    public static class PokerPlayer implements Player {
        private final String id;
        private final Hand hand = new Hand();
        private int chips;

        public PokerPlayer(String id, int initialChips) {
            if (id == null || id.isBlank()) {
                throw new GameStateException("Player id must not be blank.");
            }
            if (initialChips < 0) {
                throw new GameStateException("Initial chips cannot be negative.");
            }
            this.id = id;
            this.chips = initialChips;
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public Hand getHand() {
            return hand;
        }

        public int getChips() {
            return chips;
        }

        public void deductChips(int amount) {
            if (amount < 0 || amount > chips) {
                throw new GameStateException("Invalid chip deduction of " + amount + " for player " + id);
            }
            this.chips -= amount;
        }

        public void awardChips(int amount) {
            this.chips += amount;
        }
    }

    private final Deck deck;
    private final List<PokerPlayer> players;
    private final Set<String> foldedPlayerIds = new HashSet<>();
    private final List<Card> communityCards = new ArrayList<>(5);
    private final PokerHandEvaluator evaluator = new PokerHandEvaluator();
    private Stage currentStage = Stage.PRE_FLOP;
    private boolean showdownResolved = false;
    private int pot = 0;

    /**
     * Initializes a new Texas Hold'em hand and deals 2 hole cards to each player.
     *
     * @param deck    shuffled deck containing enough cards for hole deals, 3 burns, and 5 board cards
     * @param players list of 2 to 9 players with unique IDs
     */
    public TexasHoldemEngine(Deck deck, List<PokerPlayer> players) {
        Objects.requireNonNull(deck, "Deck must not be null");
        if (players == null || players.size() < 2 || players.size() > 9) {
            throw new GameStateException("Texas Hold'em requires between 2 and 9 players.");
        }
        Set<String> seenIds = new HashSet<>();
        for (PokerPlayer p : players) {
            Objects.requireNonNull(p, "Player must not be null");
            if (!seenIds.add(p.getId())) {
                throw new GameStateException("Duplicate player ID detected: " + p.getId());
            }
        }
        int requiredCards = players.size() * 2 + 8; // 2 hole cards per player + 3 burn cards + 5 board cards
        if (deck.size() < requiredCards) {
            throw new GameStateException("Deck requires at least " + requiredCards + " cards for this table.");
        }
        this.deck = deck;
        this.players = new ArrayList<>(players);
        for (PokerPlayer player : this.players) {
            player.getHand().clear();
            player.getHand().addCards(this.deck.deal(2));
        }
    }

    /**
     * Places a bet into the central pot on behalf of a non-folded player.
     *
     * @param playerId player identifier
     * @param amount   chip amount to bet
     */
    public void placeBet(String playerId, int amount) {
        if (showdownResolved || currentStage == Stage.SHOWDOWN) {
            throw new GameStateException("Cannot bet after SHOWDOWN.");
        }
        if (foldedPlayerIds.contains(playerId)) {
            throw new GameStateException("Folded player " + playerId + " cannot place bets.");
        }
        PokerPlayer player = findPlayer(playerId);
        player.deductChips(amount);
        pot += amount;
    }

    /**
     * Folds a player's hand for the remainder of the round.
     *
     * @param playerId player identifier
     */
    public void fold(String playerId) {
        if (showdownResolved || currentStage == Stage.SHOWDOWN) {
            throw new GameStateException("Cannot fold after SHOWDOWN.");
        }
        findPlayer(playerId);
        if (getActivePlayers().size() <= 1) {
            throw new GameStateException("Cannot fold when only one active player remains.");
        }
        foldedPlayerIds.add(playerId);
    }

    /**
     * Advances the board state to the next street, burning 1 card before each community deal.
     */
    public void advanceStage() {
        if (showdownResolved) {
            throw new GameStateException("Hand has already been resolved.");
        }
        switch (currentStage) {
            case PRE_FLOP -> {
                deck.draw(); // Burn card
                communityCards.addAll(deck.deal(3));
                currentStage = Stage.FLOP;
            }
            case FLOP -> {
                deck.draw(); // Burn card
                communityCards.add(deck.draw());
                currentStage = Stage.TURN;
            }
            case TURN -> {
                deck.draw(); // Burn card
                communityCards.add(deck.draw());
                currentStage = Stage.RIVER;
            }
            case RIVER -> currentStage = Stage.SHOWDOWN;
            case SHOWDOWN -> throw new GameStateException("Hand is already at SHOWDOWN.");
        }
    }

    /**
     * Evaluates all remaining players at Showdown, distributes the pot, and returns winners.
     *
     * @return list of winning players (multiple in case of a split pot)
     */
    public List<PokerPlayer> resolveShowdown() {
        if (showdownResolved) {
            throw new GameStateException("Showdown has already been resolved for this hand.");
        }
        List<PokerPlayer> active = getActivePlayers();
        if (active.size() == 1) {
            PokerPlayer soleSurvivor = active.get(0);
            soleSurvivor.awardChips(pot);
            pot = 0;
            currentStage = Stage.SHOWDOWN;
            showdownResolved = true;
            return List.of(soleSurvivor);
        }
        if (currentStage != Stage.SHOWDOWN && currentStage != Stage.RIVER) {
            throw new GameStateException("Showdown requires all 5 community cards to be dealt.");
        }
        currentStage = Stage.SHOWDOWN;
        showdownResolved = true;

        EvaluatedHand bestEvaluation = null;
        List<PokerPlayer> winners = new ArrayList<>();

        for (PokerPlayer player : active) {
            List<Card> sevenCards = new ArrayList<>(communityCards);
            sevenCards.addAll(player.getHand().getCards());
            EvaluatedHand evaluated = evaluator.evaluateBestHand(sevenCards);

            if (bestEvaluation == null || evaluated.compareTo(bestEvaluation) > 0) {
                bestEvaluation = evaluated;
                winners.clear();
                winners.add(player);
            } else if (evaluated.compareTo(bestEvaluation) == 0) {
                winners.add(player);
            }
        }

        int share = pot / winners.size();
        int remainder = pot % winners.size();
        for (int i = 0; i < winners.size(); i++) {
            winners.get(i).awardChips(share + (i == 0 ? remainder : 0));
        }
        pot = 0;
        return winners;
    }

    private PokerPlayer findPlayer(String playerId) {
        return players.stream()
                .filter(p -> p.getId().equals(playerId))
                .findFirst()
                .orElseThrow(() -> new GameStateException("Unknown player: " + playerId));
    }

    public List<PokerPlayer> getActivePlayers() {
        return players.stream()
                .filter(p -> !foldedPlayerIds.contains(p.getId()))
                .toList();
    }

    public List<Card> getCommunityCards() {
        return Collections.unmodifiableList(communityCards);
    }

    public Stage getCurrentStage() {
        return currentStage;
    }

    public int getPot() {
        return pot;
    }

    public boolean isShowdownResolved() {
        return showdownResolved;
    }
}