package com.blackjackfable.backend.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class HandScorerTest {

	@Test
	void emptyHandScoresZero() {
		assertThat(HandScorer.score(List.of())).isZero();
	}

	@Test
	void numberCardsScoreFaceValue() {
		assertThat(HandScorer.score(Cards.of("2", "7", "9"))).isEqualTo(18);
	}

	@Test
	void faceCardsScoreTen() {
		assertThat(HandScorer.score(Cards.of("J", "Q"))).isEqualTo(20);
		assertThat(HandScorer.score(Cards.of("K", "10"))).isEqualTo(20);
	}

	@Test
	void aceCountsAsElevenWhenItFits() {
		List<Card> hand = Cards.of("A", "6");
		assertThat(HandScorer.score(hand)).isEqualTo(17);
		assertThat(HandScorer.isSoft(hand)).isTrue();
	}

	@Test
	void aceDropsToOneWhenElevenWouldBust() {
		List<Card> hand = Cards.of("A", "6", "10");
		assertThat(HandScorer.score(hand)).isEqualTo(17);
		assertThat(HandScorer.isSoft(hand)).isFalse();
	}

	@Test
	void onlyOneAceCountsAsEleven() {
		assertThat(HandScorer.score(Cards.of("A", "A"))).isEqualTo(12);
		assertThat(HandScorer.isSoft(Cards.of("A", "A"))).isTrue();
		assertThat(HandScorer.score(Cards.of("A", "A", "9"))).isEqualTo(21);
		assertThat(HandScorer.score(Cards.of("A", "A", "A", "A"))).isEqualTo(14);
	}

	@Test
	void multipleAcesAllDropToOneWhenNeeded() {
		List<Card> hand = Cards.of("A", "A", "10", "9");
		assertThat(HandScorer.score(hand)).isEqualTo(21);
		assertThat(HandScorer.isSoft(hand)).isFalse();
	}

	@Test
	void softHandBecomesHardAfterHit() {
		assertThat(HandScorer.score(Cards.of("A", "7"))).isEqualTo(18);
		assertThat(HandScorer.score(Cards.of("A", "7", "5"))).isEqualTo(13);
	}

	@Test
	void handWithoutAceIsNeverSoft() {
		assertThat(HandScorer.isSoft(Cards.of("5", "6"))).isFalse();
	}

	@Test
	void bustIsOverTwentyOne() {
		assertThat(HandScorer.isBust(Cards.of("K", "Q", "2"))).isTrue();
		assertThat(HandScorer.isBust(Cards.of("K", "Q", "A"))).isFalse();
		assertThat(HandScorer.score(Cards.of("K", "Q", "A"))).isEqualTo(21);
	}

	@Test
	void blackjackIsTwentyOneOnTwoCardsOnly() {
		assertThat(HandScorer.isBlackjack(Cards.of("A", "K"))).isTrue();
		assertThat(HandScorer.isBlackjack(Cards.of("10", "A"))).isTrue();
		assertThat(HandScorer.isBlackjack(Cards.of("7", "7", "7"))).isFalse();
		assertThat(HandScorer.isBlackjack(Cards.of("A", "9"))).isFalse();
	}
}
