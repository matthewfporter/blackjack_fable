package com.blackjackfable.backend.game;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GameRecordRepository extends JpaRepository<GameRecord, Long> {

	Optional<GameRecord> findFirstByOrderByIdDesc();

	List<GameRecord> findAllByOrderByIdDesc();
}
