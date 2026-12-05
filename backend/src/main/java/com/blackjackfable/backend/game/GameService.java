package com.blackjackfable.backend.game;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

/**
 * Single-user Blackjack engine. The round in progress lives in memory; completed hands are persisted as
 * {@link GameRecord}s (one per player hand, so a split round saves two), and the running balance is carried
 * by the latest record.
 */
@Service
public class GameService {

	public static final BigDecimal STARTING_BALANCE = new BigDecimal("1000.00");
	public static final int DEALER_STANDS_ON = 17;

	private static final BigDecimal BLACKJACK_PAYOUT = new BigDecimal("1.5");

	private final GameRecordRepository records;
	private final DeckFactory deckFactory;

	private Round round;

	public GameService(GameRecordRepository records, DeckFactory deckFactory) {
		this.records = records;
		this.deckFactory = deckFactory;
	}

	public synchronized GameView start(BigDecimal bet) {
		if (round != null) {
			throw new GameStateException("A hand is already in progress");
		}
		round = new Round(deckFactory.newDeck(), bet.setScale(2, RoundingMode.HALF_UP));
		List<Card> player = round.hands.get(0);
		player.add(round.deck.draw());
		round.dealer.add(round.deck.draw());
		player.add(round.deck.draw());
		round.dealer.add(round.deck.draw());

		boolean playerNatural = HandScorer.isBlackjack(player);
		boolean dealerNatural = HandScorer.isBlackjack(round.dealer);
		if (playerNatural) {
			return finish(List.of(dealerNatural ? Outcome.PUSH : Outcome.BLACKJACK));
		}
		if (dealerNatural) {
			return finish(List.of(Outcome.LOSS));
		}
		return inProgressView();
	}

	public synchronized GameView hit() {
		requireRound();
		List<Card> hand = round.hands.get(round.active);
		hand.add(round.deck.draw());
		if (HandScorer.score(hand) >= HandScorer.BLACKJACK) {
			return advance();
		}
		return inProgressView();
	}

	public synchronized GameView stand() {
		requireRound();
		return advance();
	}

	/**
	 * Splits the two starting cards into two hands, each with its own bet equal to the original, and deals one
	 * more card to each. Allowed once per round, before any hit, when the two cards have equal value.
	 */
	public synchronized GameView split() {
		requireRound();
		if (!canSplit()) {
			throw new GameStateException("Split is only allowed on two starting cards of equal value");
		}
		List<Card> first = round.hands.get(0);
		List<Card> second = new ArrayList<>();
		second.add(first.remove(1));
		round.hands.add(second);
		first.add(round.deck.draw());
		second.add(round.deck.draw());
		round.active = -1;
		return advance();
	}

	/** The round in progress, if any, as the player may see it. */
	public synchronized Optional<GameView> current() {
		return round == null ? Optional.empty() : Optional.of(inProgressView());
	}

	public List<GameRecord> history() {
		return records.findAllByOrderByIdDesc();
	}

	/** Two starting cards of equal value (any two ten-value cards count), on a round not yet split. */
	private boolean canSplit() {
		if (round.hands.size() != 1) {
			return false;
		}
		List<Card> hand = round.hands.get(0);
		return hand.size() == 2 && hand.get(0).rank().value() == hand.get(1).rank().value();
	}

	/** Moves on to the next hand that still needs a decision (a hand on 21 stands by itself), or settles. */
	private GameView advance() {
		do {
			round.active++;
		}
		while (round.active < round.hands.size()
				&& HandScorer.score(round.hands.get(round.active)) == HandScorer.BLACKJACK);
		return round.active < round.hands.size() ? inProgressView() : settle();
	}

	/**
	 * Dealer draws to 17: hits on 16 or less, stands on any 17 or more (including soft 17). The dealer does not
	 * draw when every player hand has bust. Each hand is then settled against the dealer on its own.
	 */
	private GameView settle() {
		if (!round.hands.stream().allMatch(HandScorer::isBust)) {
			while (HandScorer.score(round.dealer) < DEALER_STANDS_ON) {
				round.dealer.add(round.deck.draw());
			}
		}
		int dealer = HandScorer.score(round.dealer);
		return finish(round.hands.stream().map(hand -> showdown(HandScorer.score(hand), dealer)).toList());
	}

	/** A hand that reaches the showdown never pays as a natural, so a split 21 is a plain win. */
	private static Outcome showdown(int player, int dealer) {
		if (player > HandScorer.BLACKJACK) {
			return Outcome.LOSS;
		}
		if (dealer > HandScorer.BLACKJACK || player > dealer) {
			return Outcome.WIN;
		}
		return player == dealer ? Outcome.PUSH : Outcome.LOSS;
	}

	/** Records every hand with its outcome (same order as the hands) and closes the round. */
	private GameView finish(List<Outcome> outcomes) {
		Round finished = round;
		boolean split = finished.hands.size() > 1;
		String dealerCodes = codes(finished.dealer);
		int dealerScore = HandScorer.score(finished.dealer);
		Instant now = Instant.now();

		BigDecimal balance = currentBalance();
		BigDecimal total = BigDecimal.ZERO.setScale(2);
		List<GameRecord> saved = new ArrayList<>();
		List<HandView> views = new ArrayList<>();
		for (int i = 0; i < finished.hands.size(); i++) {
			List<Card> hand = finished.hands.get(i);
			Outcome outcome = outcomes.get(i);
			BigDecimal delta = payout(outcome, finished.bet);
			balance = balance.add(delta);
			total = total.add(delta);
			int score = HandScorer.score(hand);
			saved.add(new GameRecord(codes(hand), dealerCodes, score, dealerScore, outcome, finished.bet, delta,
					balance, now, split ? i + 1 : null));
			views.add(new HandView(List.copyOf(hand), score, outcome, finished.bet, delta));
		}
		records.saveAll(saved);
		round = null;
		return new GameView(RoundStatus.FINISHED, views, null, false, List.copyOf(finished.dealer), dealerScore,
				total, balance);
	}

	private static BigDecimal payout(Outcome outcome, BigDecimal bet) {
		return switch (outcome) {
			case WIN -> bet;
			case BLACKJACK -> bet.multiply(BLACKJACK_PAYOUT).setScale(2, RoundingMode.HALF_UP);
			case PUSH -> BigDecimal.ZERO.setScale(2);
			case LOSS -> bet.negate();
		};
	}

	private GameView inProgressView() {
		List<Card> faceUp = List.of(round.dealer.get(0));
		List<HandView> views = round.hands.stream()
			.map(hand -> new HandView(List.copyOf(hand), HandScorer.score(hand), null, round.bet, null))
			.toList();
		return new GameView(RoundStatus.IN_PROGRESS, views, round.active, canSplit(), faceUp,
				HandScorer.score(faceUp), null, currentBalance());
	}

	private BigDecimal currentBalance() {
		return records.findFirstByOrderByIdDesc().map(GameRecord::getBalance).orElse(STARTING_BALANCE);
	}

	private void requireRound() {
		if (round == null) {
			throw new GameStateException("No hand in progress; start one first");
		}
	}

	private static String codes(List<Card> hand) {
		return hand.stream().map(Card::code).collect(Collectors.joining(" "));
	}

	private static final class Round {

		private final Deck deck;
		/** Bet on each player hand. */
		private final BigDecimal bet;
		/** One hand, or two after a split. */
		private final List<List<Card>> hands = new ArrayList<>();
		private final List<Card> dealer = new ArrayList<>();
		/** Index into {@link #hands} of the hand being played. */
		private int active;

		private Round(Deck deck, BigDecimal bet) {
			this.deck = deck;
			this.bet = bet;
			this.hands.add(new ArrayList<>());
		}
	}
}
