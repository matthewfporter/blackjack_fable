package com.blackjackfable.backend.config;

import java.security.SecureRandom;

import com.blackjackfable.backend.game.Deck;
import com.blackjackfable.backend.game.DeckFactory;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class GameConfig implements WebMvcConfigurer {

	static final String FRONTEND_ORIGIN = "http://localhost:4202";

	@Override
	public void addCorsMappings(CorsRegistry registry) {
		registry.addMapping("/api/**").allowedOrigins(FRONTEND_ORIGIN).allowedMethods("GET", "POST");
	}

	/** A freshly shuffled 52-card deck for every hand. */
	@Bean
	public DeckFactory deckFactory() {
		SecureRandom random = new SecureRandom();
		return () -> Deck.shuffled(random);
	}
}
