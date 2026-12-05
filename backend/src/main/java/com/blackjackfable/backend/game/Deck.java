package com.blackjackfable.backend.game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;

public class Deck {

	private final Deque<Card> cards;

	/** A deck that deals the given cards in order (first element is dealt first). */
	public Deck(List<Card> cardsInDealOrder) {
		this.cards = new ArrayDeque<>(cardsInDealOrder);
	}

	public static Deck shuffled(Random random) {
		List<Card> cards = new ArrayList<>(52);
		for (Suit suit : Suit.values()) {
			for (Rank rank : Rank.values()) {
				cards.add(new Card(rank, suit));
			}
		}
		Collections.shuffle(cards, random);
		return new Deck(cards);
	}

	public Card draw() {
		Card card = cards.poll();
		if (card == null) {
			throw new IllegalStateException("Deck is empty");
		}
		return card;
	}

	public int remaining() {
		return cards.size();
	}
}
