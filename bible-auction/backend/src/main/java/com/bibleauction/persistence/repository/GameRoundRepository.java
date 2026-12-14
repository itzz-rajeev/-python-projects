package com.bibleauction.persistence.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bibleauction.persistence.entity.GameRoundEntity;

public interface GameRoundRepository extends JpaRepository<GameRoundEntity, UUID> {
    List<GameRoundEntity> findBySessionIdOrderByRoundNumber(UUID sessionId);
}
