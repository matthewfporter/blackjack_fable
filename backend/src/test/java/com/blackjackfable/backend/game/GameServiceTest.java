package com.blackjackfable.backend.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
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

	@SuppressWarnings("unchecked")
	private List<GameRecord> savedRecords() {
		ArgumentCaptor<List<GameRecord>> captor = ArgumentCaptor.forClass(List.class);
		verify(records).saveAll(captor.capture());
		return captor.getValue();
	}

	private GameRecord savedRecord() {
		List<GameRecord> saved = savedRecords();
		assertThat(saved).hasSize(1);
		return saved.get(0);
	}

	@Test
	void startDealsTwoCardsEachAndHidesTheHoleCard() {
		GameView view = serviceDealing("10", "9", "5", "K").start(BET);

		assertThat(view.status()).isEqualTo(RoundStatus.IN_PROGRESS);
		assertThat(view.hands().get(0).cards()).isEqualTo(Cards.of("10", "5"));
		assertThat(view.hands().get(0).score()).isEqualTo(15);
		assertThat(view.dealerHand()).isEqualTo(Cards.of("9"));
		assertThat(view.dealerScore()).isEqualTo(9);
		assertThat(view.hands().get(0).outcome()).isNull();
		assertThat(view.activeHand()).isZero();
		assertThat(view.canSplit()).isFalse();
		assertThat(view.balance()).isEqualByComparingTo(GameService.STARTING_BALANCE);
		verify(records, never()).saveAll(any());
	}

	@Test
	void dealerHitsOnSixteen() {
		GameService game = serviceDealing("10", "10", "9", "6", "5");
		game.start(BET);

		GameView view = game.stand();

		assertThat(view.dealerHand()).isEqualTo(Cards.of("10", "6", "5"));
		assertThat(view.dealerScore()).isEqualTo(21);
		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.LOSS);
		assertThat(view.balanceDelta()).isEqualByComparingTo("-10");
		assertThat(view.balance()).isEqualByComparingTo("990");
	}

	@Test
	void dealerStandsOnSeventeen() {
		GameService game = serviceDealing("10", "10", "9", "7", "4");
		game.start(BET);

		GameView view = game.stand();

		assertThat(view.dealerHand()).isEqualTo(Cards.of("10", "7"));
		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.WIN);
		assertThat(view.balance()).isEqualByComparingTo("1010");
	}

	@Test
	void dealerStandsOnSoftSeventeen() {
		GameService game = serviceDealing("10", "A", "8", "6", "4");
		game.start(BET);

		GameView view = game.stand();

		assertThat(view.dealerHand()).isEqualTo(Cards.of("A", "6"));
		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.WIN);
	}

	@Test
	void dealerBustMeansPlayerWins() {
		GameService game = serviceDealing("10", "10", "2", "6", "K");
		game.start(BET);

		assertThat(game.stand().hands().get(0).outcome()).isEqualTo(Outcome.WIN);
	}

	@Test
	void equalScoresPush() {
		GameService game = serviceDealing("10", "10", "8", "8");
		game.start(BET);

		GameView view = game.stand();

		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.PUSH);
		assertThat(view.balanceDelta()).isEqualByComparingTo("0");
	}

	@Test
	void playerBustLosesWithoutDealerDrawing() {
		GameService game = serviceDealing("10", "10", "6", "6", "K", "5");
		game.start(BET);

		GameView view = game.hit();

		assertThat(view.status()).isEqualTo(RoundStatus.FINISHED);
		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.LOSS);
		assertThat(view.hands().get(0).score()).isEqualTo(26);
		assertThat(view.dealerHand()).isEqualTo(Cards.of("10", "6"));
	}

	@Test
	void hitKeepsHandOpenWhileUnderTwentyOne() {
		GameService game = serviceDealing("5", "10", "6", "7", "4");
		game.start(BET);

		GameView view = game.hit();

		assertThat(view.status()).isEqualTo(RoundStatus.IN_PROGRESS);
		assertThat(view.hands().get(0).score()).isEqualTo(15);
	}

	@Test
	void hittingToTwentyOneStandsAutomatically() {
		GameService game = serviceDealing("5", "10", "6", "7", "K");
		game.start(BET);

		GameView view = game.hit();

		assertThat(view.status()).isEqualTo(RoundStatus.FINISHED);
		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.WIN);
	}

	@Test
	void naturalBlackjackPaysThreeToTwoAndIsRecorded() {
		GameView view = serviceDealing("A", "9", "K", "7").start(BET);

		assertThat(view.status()).isEqualTo(RoundStatus.FINISHED);
		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.BLACKJACK);
		assertThat(view.balanceDelta()).isEqualByComparingTo("15");

		GameRecord record = savedRecord();
		assertThat(record.getPlayerHand()).isEqualTo("AS KS");
		assertThat(record.getDealerHand()).isEqualTo("9S 7S");
		assertThat(record.getOutcome()).isEqualTo(Outcome.BLACKJACK);
		assertThat(record.getBet()).isEqualByComparingTo("10");
		assertThat(record.getBalanceDelta()).isEqualByComparingTo("15");
		assertThat(record.getBalance()).isEqualByComparingTo("1015");
		assertThat(record.getPlayedAt()).isNotNull();
		assertThat(record.getSplitHand()).isNull();
	}

	@Test
	void bothNaturalsPush() {
		assertThat(serviceDealing("A", "A", "K", "Q").start(BET).hands().get(0).outcome()).isEqualTo(Outcome.PUSH);
	}

	@Test
	void dealerNaturalBeatsPlayer() {
		assertThat(serviceDealing("10", "A", "9", "Q").start(BET).hands().get(0).outcome()).isEqualTo(Outcome.LOSS);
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
		assertThatThrownBy(game::split).isInstanceOf(GameStateException.class);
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

	// Split. Deal order after the first four cards: second card of hand 1, second card of hand 2, then draws.

	@Test
	void splitIsOfferedOnAPairAndOnAnyTwoTenValueCards() {
		assertThat(serviceDealing("8", "9", "8", "7").start(BET).canSplit()).isTrue();
		assertThat(serviceDealing("K", "9", "Q", "7").start(BET).canSplit()).isTrue();
		assertThat(serviceDealing("10", "9", "J", "7").start(BET).canSplit()).isTrue();
		assertThat(serviceDealing("A", "9", "A", "7").start(BET).canSplit()).isTrue();
	}

	@Test
	void splitIsNotOfferedOnUnequalValues() {
		GameService game = serviceDealing("10", "9", "5", "K");

		assertThat(game.start(BET).canSplit()).isFalse();
		assertThatThrownBy(game::split).isInstanceOf(GameStateException.class);
	}

	@Test
	void splitDealsOneCardToEachHandAndKeepsTheHoleCardHidden() {
		GameService game = serviceDealing("K", "9", "Q", "7", "5", "6");
		game.start(BET);

		GameView view = game.split();

		assertThat(view.status()).isEqualTo(RoundStatus.IN_PROGRESS);
		assertThat(view.hands()).hasSize(2);
		assertThat(view.hands().get(0).cards()).isEqualTo(Cards.of("K", "5"));
		assertThat(view.hands().get(0).score()).isEqualTo(15);
		assertThat(view.hands().get(0).bet()).isEqualByComparingTo("10");
		assertThat(view.hands().get(1).cards()).isEqualTo(Cards.of("Q", "6"));
		assertThat(view.hands().get(1).bet()).isEqualByComparingTo("10");
		assertThat(view.activeHand()).isZero();
		assertThat(view.canSplit()).isFalse();
		assertThat(view.dealerHand()).isEqualTo(Cards.of("9"));
		assertThat(view.balanceDelta()).isNull();
		assertThat(game.current()).contains(view);
		verify(records, never()).saveAll(any());
	}

	@Test
	void cannotSplitAfterAHitOrASecondTime() {
		GameService hitFirst = serviceDealing("4", "9", "4", "7", "2");
		hitFirst.start(BET);
		assertThat(hitFirst.hit().canSplit()).isFalse();
		assertThatThrownBy(hitFirst::split).isInstanceOf(GameStateException.class);

		// The split hands are themselves pairs (8 8 and 8 8), and still may not be split again.
		GameService splitTwice = serviceDealing("8", "9", "8", "7", "8", "8");
		splitTwice.start(BET);
		assertThat(splitTwice.split().canSplit()).isFalse();
		assertThatThrownBy(splitTwice::split).isInstanceOf(GameStateException.class);
	}

	@Test
	void splitHandsArePlayedInOrderThenSettledSeparately() {
		// Hand 1: 8 3 +9 = 20. Hand 2: 8 7 = 15. Dealer: 10 8 = 18.
		GameService game = serviceDealing("8", "10", "8", "8", "3", "7", "9");
		game.start(BET);
		game.split();

		GameView afterHit = game.hit();
		assertThat(afterHit.activeHand()).isZero();
		assertThat(afterHit.hands().get(0).score()).isEqualTo(20);

		GameView afterStand = game.stand();
		assertThat(afterStand.status()).isEqualTo(RoundStatus.IN_PROGRESS);
		assertThat(afterStand.activeHand()).isEqualTo(1);

		GameView view = game.stand();
		assertThat(view.status()).isEqualTo(RoundStatus.FINISHED);
		assertThat(view.activeHand()).isNull();
		assertThat(view.dealerHand()).isEqualTo(Cards.of("10", "8"));
		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.WIN);
		assertThat(view.hands().get(0).balanceDelta()).isEqualByComparingTo("10");
		assertThat(view.hands().get(1).outcome()).isEqualTo(Outcome.LOSS);
		assertThat(view.hands().get(1).balanceDelta()).isEqualByComparingTo("-10");
		assertThat(view.balanceDelta()).isEqualByComparingTo("0");
		assertThat(view.balance()).isEqualByComparingTo("1000");
	}

	@Test
	void splitRoundSavesOneRecordPerHandWithARunningBalance() {
		// Hand 1: 9 K = 19. Hand 2: 9 Q = 19. Dealer: 10 8 = 18.
		GameService game = serviceDealing("9", "10", "9", "8", "K", "Q");
		game.start(BET);
		game.split();
		game.stand();
		GameView view = game.stand();

		assertThat(view.balanceDelta()).isEqualByComparingTo("20");
		assertThat(view.balance()).isEqualByComparingTo("1020");

		List<GameRecord> saved = savedRecords();
		assertThat(saved).hasSize(2);
		assertThat(saved.get(0).getSplitHand()).isEqualTo(1);
		assertThat(saved.get(0).getPlayerHand()).isEqualTo("9S KS");
		assertThat(saved.get(0).getDealerHand()).isEqualTo("10S 8S");
		assertThat(saved.get(0).getBet()).isEqualByComparingTo("10");
		assertThat(saved.get(0).getBalanceDelta()).isEqualByComparingTo("10");
		assertThat(saved.get(0).getBalance()).isEqualByComparingTo("1010");
		assertThat(saved.get(1).getSplitHand()).isEqualTo(2);
		assertThat(saved.get(1).getPlayerHand()).isEqualTo("9S QS");
		assertThat(saved.get(1).getBalanceDelta()).isEqualByComparingTo("10");
		assertThat(saved.get(1).getBalance()).isEqualByComparingTo("1020");
	}

	@Test
	void bustOnFirstSplitHandMovesToTheSecondAndDealerStillPlays() {
		// Hand 1: 8 6 +K = 24. Hand 2: 8 10 = 18. Dealer: 10 6 +4 = 20.
		GameService game = serviceDealing("8", "10", "8", "6", "6", "10", "K", "4");
		game.start(BET);
		game.split();

		GameView afterBust = game.hit();
		assertThat(afterBust.status()).isEqualTo(RoundStatus.IN_PROGRESS);
		assertThat(afterBust.activeHand()).isEqualTo(1);

		GameView view = game.stand();
		assertThat(view.dealerHand()).isEqualTo(Cards.of("10", "6", "4"));
		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.LOSS);
		assertThat(view.hands().get(1).outcome()).isEqualTo(Outcome.LOSS);
		assertThat(view.balanceDelta()).isEqualByComparingTo("-20");
	}

	@Test
	void bustedSplitHandLosesEvenWhenTheDealerBusts() {
		// Hand 1: 8 6 +K = 24. Hand 2: 8 10 = 18. Dealer: 10 6 +K = 26.
		GameService game = serviceDealing("8", "10", "8", "6", "6", "10", "K", "K");
		game.start(BET);
		game.split();
		game.hit();

		GameView view = game.stand();

		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.LOSS);
		assertThat(view.hands().get(1).outcome()).isEqualTo(Outcome.WIN);
		assertThat(view.balanceDelta()).isEqualByComparingTo("0");
	}

	@Test
	void dealerDoesNotDrawWhenBothSplitHandsBust() {
		// Hand 1: 8 6 +K = 24. Hand 2: 8 5 +Q = 23. Dealer stays on 10 6.
		GameService game = serviceDealing("8", "10", "8", "6", "6", "5", "K", "Q", "4");
		game.start(BET);
		game.split();
		game.hit();

		GameView view = game.hit();

		assertThat(view.status()).isEqualTo(RoundStatus.FINISHED);
		assertThat(view.dealerHand()).isEqualTo(Cards.of("10", "6"));
		assertThat(view.hands()).extracting(HandView::outcome).containsExactly(Outcome.LOSS, Outcome.LOSS);
		assertThat(view.balance()).isEqualByComparingTo("980");
	}

	@Test
	void twentyOneAfterASplitPaysEvenMoneyAndStandsAutomatically() {
		// Hand 1: A K = 21, skipped. Hand 2: A 9 = 20. Dealer: 10 9 = 19.
		GameService game = serviceDealing("A", "10", "A", "9", "K", "9");
		game.start(BET);

		GameView afterSplit = game.split();
		assertThat(afterSplit.activeHand()).isEqualTo(1);

		GameView view = game.stand();
		assertThat(view.hands().get(0).outcome()).isEqualTo(Outcome.WIN);
		assertThat(view.hands().get(0).balanceDelta()).isEqualByComparingTo("10");
		assertThat(view.hands().get(1).outcome()).isEqualTo(Outcome.WIN);
		assertThat(view.balance()).isEqualByComparingTo("1020");
	}

	@Test
	void splitSettlesAtOnceWhenBothHandsMakeTwentyOne() {
		// Hand 1: K A, hand 2: Q A. Dealer: 9 8 = 17.
		GameService game = serviceDealing("K", "9", "Q", "8", "A", "A");
		game.start(BET);

		GameView view = game.split();

		assertThat(view.status()).isEqualTo(RoundStatus.FINISHED);
		assertThat(view.hands()).extracting(HandView::outcome).containsExactly(Outcome.WIN, Outcome.WIN);
		assertThat(view.balanceDelta()).isEqualByComparingTo("20");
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
