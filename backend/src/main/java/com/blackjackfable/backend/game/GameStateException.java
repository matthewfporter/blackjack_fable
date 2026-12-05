package com.blackjackfable.backend.game;

/** The requested action is not allowed in the current state of the game. */
public class GameStateException extends RuntimeException {

	public GameStateException(String message) {
		super(message);
	}
}
