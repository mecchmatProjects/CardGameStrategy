package cardgames.preferans;

import cardgames.core.domain.Card;
import cardgames.core.domain.Deck;
import cardgames.core.domain.Hand;
import cardgames.core.domain.Player;
import cardgames.core.domain.Suit;
import cardgames.core.exception.GameStateException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Implements 3-player Classic Preferans game mechanics:
 * - 32-card deck (7 through Ace) dealt as 10 cards per player + 2-card Widow (Talon).
 * - Competitive contract bidding and atomic widow exchange.
 * - Mandatory suit-following and mandatory trump-playing (when void in led suit) trick mechanics.
 * - Classic Pool (Bullet), Mountain (Penalty), and Whist ledger scoring.
 */
public class PreferansGameEngine {

    /**
     * Concrete Preferans player with Pool, Mountain, and Whist score ledgers.
     */
    public static class PreferansPlayer implements Player {
        private final String id;
        private final Hand hand = new Hand();
        private int poolPoints = 0;
        private int mountainPoints = 0;
        private int whistPoints = 0;
        private int tricksWon = 0;

        public PreferansPlayer(String id) {
            if (id == null || id.isBlank()) {
                throw new GameStateException("Player id must not be blank.");
            }
            this.id = id;
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public Hand getHand() {
            return hand;
        }

        public void addPool(int pts) {
            this.poolPoints += pts;
        }

        public void addMountain(int pts) {
            this.mountainPoints += pts;
        }

        public void addWhist(int pts) {
            this.whistPoints += pts;
        }

        public void incrementTricks() {
            this.tricksWon++;
        }

        public int getPoolPoints() {
            return poolPoints;
        }

        public int getMountainPoints() {
            return mountainPoints;
        }

        public int getWhistPoints() {
            return whistPoints;
        }

        public int getTricksWon() {
            return tricksWon;
        }
    }

    private final List<PreferansPlayer> players;
    private final List<Card> widow = new ArrayList<>(2);
    private PreferansContract highestContract = null;
    private int declarerIndex = -1;
    private int tricksPlayed = 0;
    private boolean dealScored = false;

    /**
     * Initializes a 3-player Preferans deal from a 32-card Preferans deck.
     *
     * @param deck    32-card Preferans deck
     * @param players exactly 3 Preferans players
     */
    public PreferansGameEngine(Deck deck, List<PreferansPlayer> players) {
        Objects.requireNonNull(deck, "Deck must not be null");
        if (deck.size() != 32) {
            throw new GameStateException("Preferans requires a 32-card deck.");
        }
        if (players == null || players.size() != 3) {
            throw new GameStateException("Preferans requires exactly 3 players.");
        }
        this.players = new ArrayList<>(players);
        for (PreferansPlayer p : this.players) {
            Objects.requireNonNull(p, "Player must not be null");
            p.getHand().clear();
            p.getHand().addCards(deck.deal(10));
        }
        widow.addAll(deck.deal(2));
    }

    /**
     * Submits a contract bid for a player. A bid must strictly outrank the current highest contract.
     *
     * @param playerIndex index [0..2] of bidding player
     * @param contract    proposed PreferansContract
     */
    public void submitBid(int playerIndex, PreferansContract contract) {
        validatePlayerIndex(playerIndex);
        Objects.requireNonNull(contract, "Contract must not be null");
        if (widow.isEmpty()) {
            throw new GameStateException("Bidding is closed after widow has been claimed.");
        }
        if (highestContract != null && contract.ordinal() <= highestContract.ordinal()) {
            throw new GameStateException("Bid " + contract + " must outrank current bid " + highestContract);
        }
        highestContract = contract;
        declarerIndex = playerIndex;
    }

    /**
     * Atomically awards the 2-card Widow to the winning declarer and discards 2 specified cards
     * to restore the declarer's hand to 10 cards. Leaves state unchanged if validation fails.
     *
     * @param discard1 first card to discard
     * @param discard2 second card to discard
     */
    public void claimWidowAndDiscard(Card discard1, Card discard2) {
        if (declarerIndex == -1 || highestContract == null) {
            throw new GameStateException("Cannot claim widow before a contract is established.");
        }
        if (widow.isEmpty()) {
            throw new GameStateException("Widow has already been claimed.");
        }
        if (discard1 == null || discard2 == null || discard1.equals(discard2)) {
            throw new GameStateException("Must discard two distinct non-null cards.");
        }

        PreferansPlayer declarer = players.get(declarerIndex);
        List<Card> combined = new ArrayList<>(declarer.getHand().getCards());
        combined.addAll(widow);

        if (!combined.contains(discard1) || !combined.contains(discard2)) {
            throw new GameStateException("Both discard cards must belong to declarer's hand or widow.");
        }

        declarer.getHand().addCards(widow);
        widow.clear();
        declarer.getHand().removeCard(discard1);
        declarer.getHand().removeCard(discard2);
    }

    /**
     * Validates whether playing candidateCard from a player's hand is legal given ledSuit
     * and active trumpSuit. Players must follow ledSuit; if void in ledSuit and holding
     * trump cards, they must play a trump card.
     *
     * @param hand          the player's current hand
     * @param candidateCard the card the player intends to play
     * @param ledSuit       suit of the first card played in the trick (null if leading)
     * @param trumpSuit     contract trump suit (null for No-Trump or Misere)
     * @return true if the play conforms to Preferans rules
     */
    public boolean isValidPlay(Hand hand, Card candidateCard, Suit ledSuit, Suit trumpSuit) {
        if (hand == null || candidateCard == null || !hand.getCards().contains(candidateCard)) {
            return false;
        }
        if (ledSuit == null) {
            return true;
        }
        if (candidateCard.suit() == ledSuit) {
            return true;
        }
        if (hand.hasSuit(ledSuit)) {
            return false;
        }
        if (trumpSuit != null && hand.hasSuit(trumpSuit)) {
            return candidateCard.suit() == trumpSuit;
        }
        return true;
    }

    /**
     * Atomically validates and resolves a 3-card trick, awarding it to the winning player.
     *
     * @param leaderIndex index [0..2] of the player who led the trick
     * @param card0       card played by leader
     * @param card1       card played by second player
     * @param card2       card played by third player
     * @return index [0..2] of the player who won the trick
     */
    public int playTrick(int leaderIndex, Card card0, Card card1, Card card2) {
        if (highestContract == null) {
            throw new GameStateException("Contract must be set before playing tricks.");
        }
        if (!widow.isEmpty()) {
            throw new GameStateException("Declarer must claim and discard the widow before playing tricks.");
        }
        if (tricksPlayed >= 10) {
            throw new GameStateException("All 10 tricks have already been played.");
        }
        validatePlayerIndex(leaderIndex);
        Objects.requireNonNull(card0, "Led card must not be null");

        Suit ledSuit = card0.suit();
        Suit trumpSuit = highestContract.getTrumpSuit();
        Card[] played = {card0, card1, card2};

        // Validate all 3 plays before mutating any player's hand
        for (int offset = 0; offset < 3; offset++) {
            int pIdx = (leaderIndex + offset) % 3;
            Hand hand = players.get(pIdx).getHand();
            Suit effectiveLed = (offset == 0) ? null : ledSuit;
            if (!isValidPlay(hand, played[offset], effectiveLed, trumpSuit)) {
                throw new GameStateException("Illegal card play " + played[offset] + " by player " + players.get(pIdx).getId());
            }
        }

        for (int offset = 0; offset < 3; offset++) {
            int pIdx = (leaderIndex + offset) % 3;
            players.get(pIdx).getHand().removeCard(played[offset]);
        }

        int winningOffset = 0;
        Card winningCard = card0;
        for (int offset = 1; offset < 3; offset++) {
            if (beats(played[offset], winningCard, trumpSuit)) {
                winningOffset = offset;
                winningCard = played[offset];
            }
        }

        int winnerIndex = (leaderIndex + winningOffset) % 3;
        players.get(winnerIndex).incrementTricks();
        tricksPlayed++;
        return winnerIndex;
    }

    private boolean beats(Card challenger, Card currentBest, Suit trumpSuit) {
        if (challenger.suit() == currentBest.suit()) {
            return challenger.rank().getNumericValue() > currentBest.rank().getNumericValue();
        }
        return trumpSuit != null && challenger.suit() == trumpSuit;
    }

    /**
     * Calculates and applies end-of-deal Pool, Mountain, and Whist points after all 10 tricks finish.
     */
    public void scoreDeal() {
        if (highestContract == null || declarerIndex == -1) {
            throw new GameStateException("No active contract to score.");
        }
        if (tricksPlayed != 10) {
            throw new GameStateException("Cannot score deal before all 10 tricks are completed.");
        }
        if (dealScored) {
            throw new GameStateException("Deal has already been scored.");
        }
        dealScored = true;

        PreferansPlayer declarer = players.get(declarerIndex);
        int declarerTricks = declarer.getTricksWon();
        int baseValue = highestContract.getBasePoolValue();

        if (highestContract.isMisere()) {
            if (declarerTricks == 0) {
                declarer.addPool(baseValue);
            } else {
                declarer.addMountain(declarerTricks * baseValue);
            }
            return;
        }

        int required = highestContract.getRequiredTricks();
        if (declarerTricks >= required) {
            declarer.addPool(baseValue);
            for (int i = 0; i < 3; i++) {
                if (i != declarerIndex) {
                    PreferansPlayer defender = players.get(i);
                    defender.addWhist(defender.getTricksWon() * baseValue);
                }
            }
        } else {
            int undertricks = required - declarerTricks;
            declarer.addMountain(undertricks * baseValue);
            for (int i = 0; i < 3; i++) {
                if (i != declarerIndex) {
                    PreferansPlayer defender = players.get(i);
                    defender.addWhist((defender.getTricksWon() + undertricks) * baseValue);
                }
            }
        }
    }

    private void validatePlayerIndex(int idx) {
        if (idx < 0 || idx >= 3) {
            throw new GameStateException("Player index must be 0, 1, or 2.");
        }
    }

    public List<PreferansPlayer> getPlayers() {
        return Collections.unmodifiableList(players);
    }

    public List<Card> getWidow() {
        return Collections.unmodifiableList(widow);
    }

    public PreferansContract getHighestContract() {
        return highestContract;
    }

    public int getDeclarerIndex() {
        return declarerIndex;
    }

    public int getTricksPlayed() {
        return tricksPlayed;
    }
}