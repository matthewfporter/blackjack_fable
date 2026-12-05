package com.blackjackfable.backend.game;

import java.math.BigDecimal;
import java.util.List;

/**
 * What the client may see of a hand. While the hand is in progress the dealer's hole card is withheld, so
 * {@code dealerHand} and {@code dealerScore} cover only the face-up card, and {@code outcome} and
 * {@code balanceDelta} are null.
 */
public record GameView(RoundStatus status, List<Card> playerHand, int playerScore, List<Card> dealerHand,
		int dealerScore, Outcome outcome, BigDecimal bet, BigDecimal balanceDelta, BigDecimal balance) {
}
