package com.blackjackfable.backend.game;

/** Supplies a fresh deck for each hand. */
@FunctionalInterface
public interface DeckFactory {

	Deck newDeck();
}
