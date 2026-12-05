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
 * Single-user Blackjack engine. The hand in progress lives in memory; completed hands are persisted as
 * {@link GameRecord}s, and the running balance is carried by the latest record.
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
		round.player.add(round.deck.draw());
		round.dealer.add(round.deck.draw());
		round.player.add(round.deck.draw());
		round.dealer.add(round.deck.draw());

		boolean playerNatural = HandScorer.isBlackjack(round.player);
		boolean dealerNatural = HandScorer.isBlackjack(round.dealer);
		if (playerNatural) {
			return finish(dealerNatural ? Outcome.PUSH : Outcome.BLACKJACK);
		}
		if (dealerNatural) {
			return finish(Outcome.LOSS);
		}
		return inProgressView();
	}

	public synchronized GameView hit() {
		requireRound();
		round.player.add(round.deck.draw());
		int score = HandScorer.score(round.player);
		if (score > HandScorer.BLACKJACK) {
			return finish(Outcome.LOSS);
		}
		if (score == HandScorer.BLACKJACK) {
			return playDealer();
		}
		return inProgressView();
	}

	public synchronized GameView stand() {
		requireRound();
		return playDealer();
	}

	/** The hand in progress, if any, as the player may see it. */
	public synchronized Optional<GameView> current() {
		return round == null ? Optional.empty() : Optional.of(inProgressView());
	}

	public List<GameRecord> history() {
		return records.findAllByOrderByIdDesc();
	}

	/** Dealer draws to 17: hits on 16 or less, stands on any 17 or more (including soft 17). */
	private GameView playDealer() {
		while (HandScorer.score(round.dealer) < DEALER_STANDS_ON) {
			round.dealer.add(round.deck.draw());
		}
		int dealer = HandScorer.score(round.dealer);
		int player = HandScorer.score(round.player);
		if (dealer > HandScorer.BLACKJACK || player > dealer) {
			return finish(Outcome.WIN);
		}
		return finish(player == dealer ? Outcome.PUSH : Outcome.LOSS);
	}

	private GameView finish(Outcome outcome) {
		Round finished = round;
		BigDecimal delta = switch (outcome) {
			case WIN -> finished.bet;
			case BLACKJACK -> finished.bet.multiply(BLACKJACK_PAYOUT).setScale(2, RoundingMode.HALF_UP);
			case PUSH -> BigDecimal.ZERO.setScale(2);
			case LOSS -> finished.bet.negate();
		};
		BigDecimal balance = currentBalance().add(delta);
		int playerScore = HandScorer.score(finished.player);
		int dealerScore = HandScorer.score(finished.dealer);
		records.save(new GameRecord(codes(finished.player), codes(finished.dealer), playerScore, dealerScore,
				outcome, finished.bet, delta, balance, Instant.now()));
		round = null;
		return new GameView(RoundStatus.FINISHED, List.copyOf(finished.player), playerScore,
				List.copyOf(finished.dealer), dealerScore, outcome, finished.bet, delta, balance);
	}

	private GameView inProgressView() {
		List<Card> faceUp = List.of(round.dealer.get(0));
		return new GameView(RoundStatus.IN_PROGRESS, List.copyOf(round.player), HandScorer.score(round.player),
				faceUp, HandScorer.score(faceUp), null, round.bet, null, currentBalance());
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
		private final BigDecimal bet;
		private final List<Card> player = new ArrayList<>();
		private final List<Card> dealer = new ArrayList<>();

		private Round(Deck deck, BigDecimal bet) {
			this.deck = deck;
			this.bet = bet;
		}
	}
}
