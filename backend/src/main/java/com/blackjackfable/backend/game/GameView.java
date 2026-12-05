package com.blackjackfable.backend.game;

import java.math.BigDecimal;
import java.util.List;

/**
 * What the client may see of a round. {@code hands} holds the player's hand, or both hands after a split.
 * While the round is in progress the dealer's hole card is withheld, so {@code dealerHand} and
 * {@code dealerScore} cover only the face-up card, {@code activeHand} is the index of the hand being played,
 * and {@code balanceDelta} (the total over all hands) is null. Once finished, {@code activeHand} is null and
 * {@code canSplit} is false.
 */
public record GameView(RoundStatus status, List<HandView> hands, Integer activeHand, boolean canSplit,
		List<Card> dealerHand, int dealerScore, BigDecimal balanceDelta, BigDecimal balance) {
}
