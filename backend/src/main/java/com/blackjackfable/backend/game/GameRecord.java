package com.blackjackfable.backend.game;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One completed hand. */
@Entity
@Table(name = "game_records")
public class GameRecord {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Space-separated card codes, e.g. "AS 10H". */
	@Column(nullable = false)
	private String playerHand;

	@Column(nullable = false)
	private String dealerHand;

	@Column(nullable = false)
	private int playerScore;

	@Column(nullable = false)
	private int dealerScore;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private Outcome outcome;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal bet;

	/** Change to the balance caused by this hand (negative on a loss). */
	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal balanceDelta;

	/** Running balance after this hand. */
	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal balance;

	@Column(nullable = false)
	private Instant playedAt;

	/** 1 or 2 when this hand came from a split (the two hands of one round are consecutive records); else null. */
	@Column
	private Integer splitHand;

	protected GameRecord() {
	}

	public GameRecord(String playerHand, String dealerHand, int playerScore, int dealerScore, Outcome outcome,
			BigDecimal bet, BigDecimal balanceDelta, BigDecimal balance, Instant playedAt, Integer splitHand) {
		this.playerHand = playerHand;
		this.dealerHand = dealerHand;
		this.playerScore = playerScore;
		this.dealerScore = dealerScore;
		this.outcome = outcome;
		this.bet = bet;
		this.balanceDelta = balanceDelta;
		this.balance = balance;
		this.playedAt = playedAt;
		this.splitHand = splitHand;
	}

	public Long getId() {
		return id;
	}

	public String getPlayerHand() {
		return playerHand;
	}

	public String getDealerHand() {
		return dealerHand;
	}

	public int getPlayerScore() {
		return playerScore;
	}

	public int getDealerScore() {
		return dealerScore;
	}

	public Outcome getOutcome() {
		return outcome;
	}

	public BigDecimal getBet() {
		return bet;
	}

	public BigDecimal getBalanceDelta() {
		return balanceDelta;
	}

	public BigDecimal getBalance() {
		return balance;
	}

	public Instant getPlayedAt() {
		return playedAt;
	}

	public Integer getSplitHand() {
		return splitHand;
	}
}
