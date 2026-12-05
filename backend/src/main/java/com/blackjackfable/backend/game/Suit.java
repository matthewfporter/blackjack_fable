package com.blackjackfable.backend.game;

public enum Suit {
	CLUBS("C"), DIAMONDS("D"), HEARTS("H"), SPADES("S");

	private final String code;

	Suit(String code) {
		this.code = code;
	}

	public String code() {
		return code;
	}
}
