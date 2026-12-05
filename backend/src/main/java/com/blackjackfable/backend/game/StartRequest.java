package com.blackjackfable.backend.game;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

public record StartRequest(
		@NotNull @DecimalMin("1") @Digits(integer = 6, fraction = 2) BigDecimal bet) {
}
