package com.blackjackfable.backend.game;

import java.math.BigDecimal;
import java.util.List;

/**
 * One of the player's hands. A round has one, or two after a split. {@code outcome} and {@code balanceDelta}
 * are null until the round is finished.
 */
public record HandView(List<Card> cards, int score, Outcome outcome, BigDecimal bet, BigDecimal balanceDelta) {
}
