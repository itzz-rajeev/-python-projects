package com.bibleauction.persistence.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bibleauction.persistence.entity.GameSessionEntity;

public interface GameSessionRepository extends JpaRepository<GameSessionEntity, UUID> {
    List<GameSessionEntity> findByRoomId(UUID roomId);
}
