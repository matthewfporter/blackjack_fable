package com.blackjackfable.backend.game;

import java.util.List;

public final class HandScorer {

	public static final int BLACKJACK = 21;

	private HandScorer() {
	}

	/** Best total for the hand: one Ace counts as 11 when that does not bust. */
	public static int score(List<Card> hand) {
		int hard = hardTotal(hand);
		return isSoft(hand) ? hard + 10 : hard;
	}

	/** True when an Ace is currently being counted as 11. */
	public static boolean isSoft(List<Card> hand) {
		boolean hasAce = hand.stream().anyMatch(card -> card.rank() == Rank.ACE);
		return hasAce && hardTotal(hand) + 10 <= BLACKJACK;
	}

	public static boolean isBust(List<Card> hand) {
		return score(hand) > BLACKJACK;
	}

	/** A natural: 21 on the first two cards. */
	public static boolean isBlackjack(List<Card> hand) {
		return hand.size() == 2 && score(hand) == BLACKJACK;
	}

	private static int hardTotal(List<Card> hand) {
		return hand.stream().mapToInt(card -> card.rank().value()).sum();
	}
}
