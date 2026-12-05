package com.blackjackfable.backend.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class GameServiceTest {

	private static final BigDecimal BET = new BigDecimal("10");

	private final GameRecordRepository records = mock(GameRecordRepository.class);

	/** Deal order is player, dealer, player, dealer, then draws. */
	private GameService serviceDealing(String... rankCodes) {
		when(records.findFirstByOrderByIdDesc()).thenReturn(Optional.empty());
		return new GameService(records, () -> new Deck(Cards.of(rankCodes)));
	}

	private GameRecord savedRecord() {
		ArgumentCaptor<GameRecord> captor = ArgumentCaptor.forClass(GameRecord.class);
		verify(records).save(captor.capture());
		return captor.getValue();
	}

	@Test
	void startDealsTwoCardsEachAndHidesTheHoleCard() {
		GameView view = serviceDealing("10", "9", "5", "K").start(BET);

		assertThat(view.status()).isEqualTo(RoundStatus.IN_PROGRESS);
		assertThat(view.playerHand()).isEqualTo(Cards.of("10", "5"));
		assertThat(view.playerScore()).isEqualTo(15);
		assertThat(view.dealerHand()).isEqualTo(Cards.of("9"));
		assertThat(view.dealerScore()).isEqualTo(9);
		assertThat(view.outcome()).isNull();
		assertThat(view.balance()).isEqualByComparingTo(GameService.STARTING_BALANCE);
		verify(records, never()).save(any());
	}

	@Test
	void dealerHitsOnSixteen() {
		GameService game = serviceDealing("10", "10", "9", "6", "5");
		game.start(BET);

		GameView view = game.stand();

		assertThat(view.dealerHand()).isEqualTo(Cards.of("10", "6", "5"));
		assertThat(view.dealerScore()).isEqualTo(21);
		assertThat(view.outcome()).isEqualTo(Outcome.LOSS);
		assertThat(view.balanceDelta()).isEqualByComparingTo("-10");
		assertThat(view.balance()).isEqualByComparingTo("990");
	}

	@Test
	void dealerStandsOnSeventeen() {
		GameService game = serviceDealing("10", "10", "9", "7", "4");
		game.start(BET);

		GameView view = game.stand();

		assertThat(view.dealerHand()).isEqualTo(Cards.of("10", "7"));
		assertThat(view.outcome()).isEqualTo(Outcome.WIN);
		assertThat(view.balance()).isEqualByComparingTo("1010");
	}

	@Test
	void dealerStandsOnSoftSeventeen() {
		GameService game = serviceDealing("10", "A", "8", "6", "4");
		game.start(BET);

		GameView view = game.stand();

		assertThat(view.dealerHand()).isEqualTo(Cards.of("A", "6"));
		assertThat(view.outcome()).isEqualTo(Outcome.WIN);
	}

	@Test
	void dealerBustMeansPlayerWins() {
		GameService game = serviceDealing("10", "10", "2", "6", "K");
		game.start(BET);

		assertThat(game.stand().outcome()).isEqualTo(Outcome.WIN);
	}

	@Test
	void equalScoresPush() {
		GameService game = serviceDealing("10", "10", "8", "8");
		game.start(BET);

		GameView view = game.stand();

		assertThat(view.outcome()).isEqualTo(Outcome.PUSH);
		assertThat(view.balanceDelta()).isEqualByComparingTo("0");
	}

	@Test
	void playerBustLosesWithoutDealerDrawing() {
		GameService game = serviceDealing("10", "10", "6", "6", "K", "5");
		game.start(BET);

		GameView view = game.hit();

		assertThat(view.status()).isEqualTo(RoundStatus.FINISHED);
		assertThat(view.outcome()).isEqualTo(Outcome.LOSS);
		assertThat(view.playerScore()).isEqualTo(26);
		assertThat(view.dealerHand()).isEqualTo(Cards.of("10", "6"));
	}

	@Test
	void hitKeepsHandOpenWhileUnderTwentyOne() {
		GameService game = serviceDealing("5", "10", "6", "7", "4");
		game.start(BET);

		GameView view = game.hit();

		assertThat(view.status()).isEqualTo(RoundStatus.IN_PROGRESS);
		assertThat(view.playerScore()).isEqualTo(15);
	}

	@Test
	void hittingToTwentyOneStandsAutomatically() {
		GameService game = serviceDealing("5", "10", "6", "7", "K");
		game.start(BET);

		GameView view = game.hit();

		assertThat(view.status()).isEqualTo(RoundStatus.FINISHED);
		assertThat(view.outcome()).isEqualTo(Outcome.WIN);
	}

	@Test
	void naturalBlackjackPaysThreeToTwoAndIsRecorded() {
		GameView view = serviceDealing("A", "9", "K", "7").start(BET);

		assertThat(view.status()).isEqualTo(RoundStatus.FINISHED);
		assertThat(view.outcome()).isEqualTo(Outcome.BLACKJACK);
		assertThat(view.balanceDelta()).isEqualByComparingTo("15");

		GameRecord record = savedRecord();
		assertThat(record.getPlayerHand()).isEqualTo("AS KS");
		assertThat(record.getDealerHand()).isEqualTo("9S 7S");
		assertThat(record.getOutcome()).isEqualTo(Outcome.BLACKJACK);
		assertThat(record.getBet()).isEqualByComparingTo("10");
		assertThat(record.getBalanceDelta()).isEqualByComparingTo("15");
		assertThat(record.getBalance()).isEqualByComparingTo("1015");
		assertThat(record.getPlayedAt()).isNotNull();
	}

	@Test
	void bothNaturalsPush() {
		assertThat(serviceDealing("A", "A", "K", "Q").start(BET).outcome()).isEqualTo(Outcome.PUSH);
	}

	@Test
	void dealerNaturalBeatsPlayer() {
		assertThat(serviceDealing("10", "A", "9", "Q").start(BET).outcome()).isEqualTo(Outcome.LOSS);
	}

	@Test
	void cannotStartWhileHandInProgress() {
		GameService game = serviceDealing("10", "9", "5", "K");
		game.start(BET);

		assertThatThrownBy(() -> game.start(BET)).isInstanceOf(GameStateException.class);
	}

	@Test
	void cannotHitOrStandWithoutAHand() {
		GameService game = serviceDealing();

		assertThatThrownBy(game::hit).isInstanceOf(GameStateException.class);
		assertThatThrownBy(game::stand).isInstanceOf(GameStateException.class);
	}

	@Test
	void currentExposesOnlyAnOpenHand() {
		GameService game = serviceDealing("10", "9", "5", "K");
		assertThat(game.current()).isEmpty();

		GameView started = game.start(BET);
		assertThat(game.current()).contains(started);

		game.stand();
		assertThat(game.current()).isEmpty();
	}

	@Test
	void shuffledDeckHasFiftyTwoDistinctCards() {
		Deck deck = Deck.shuffled(new java.util.Random(1));
		java.util.Set<Card> seen = new java.util.HashSet<>();
		while (deck.remaining() > 0) {
			seen.add(deck.draw());
		}
		assertThat(seen).hasSize(52);
	}
}
