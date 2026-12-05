package com.blackjackfable.backend.game;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/game")
public class GameController {

	static final BigDecimal DEFAULT_BET = new BigDecimal("10.00");

	private final GameService game;

	public GameController(GameService game) {
		this.game = game;
	}

	/** The hand in progress, or 204 when there is none. Lets a reloaded page pick the hand back up. */
	@GetMapping
	public ResponseEntity<GameView> current() {
		return game.current().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
	}

	/** Deals a new hand. The body is optional; without one the bet is {@link #DEFAULT_BET}. */
	@PostMapping("/start")
	public GameView start(@Valid @RequestBody(required = false) StartRequest request) {
		return game.start(request == null ? DEFAULT_BET : request.bet());
	}

	@PostMapping("/hit")
	public GameView hit() {
		return game.hit();
	}

	@PostMapping("/stand")
	public GameView stand() {
		return game.stand();
	}

	/** Splits the two starting cards into two hands; 409 unless they have equal value and nothing was drawn. */
	@PostMapping("/split")
	public GameView split() {
		return game.split();
	}

	/** Completed hands, newest first. */
	@GetMapping("/history")
	public List<GameRecord> history() {
		return game.history();
	}

	@ExceptionHandler(GameStateException.class)
	public ProblemDetail handleGameState(GameStateException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
	}
}
