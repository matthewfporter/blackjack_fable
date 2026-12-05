package com.blackjackfable.backend.game;

public record Card(Rank rank, Suit suit) {

	/** Short form such as "AS" or "10H". */
	public String code() {
		return rank.code() + suit.code();
	}
}
