package com.blackjackfable.backend.game;

import java.util.Arrays;
import java.util.List;

/** Test helper: builds hands from rank codes such as "A", "10", "K". Suits are irrelevant to scoring. */
final class Cards {

	private Cards() {
	}

	static List<Card> of(String... rankCodes) {
		return Arrays.stream(rankCodes).map(Cards::card).toList();
	}

	static Card card(String rankCode) {
		return Arrays.stream(Rank.values())
			.filter(rank -> rank.code().equals(rankCode))
			.findFirst()
			.map(rank -> new Card(rank, Suit.SPADES))
			.orElseThrow(() -> new IllegalArgumentException("Unknown rank: " + rankCode));
	}
}
