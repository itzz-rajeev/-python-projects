package com.bibleauction.persistence.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bibleauction.persistence.entity.LeaderboardEntryEntity;

public interface LeaderboardEntryRepository extends JpaRepository<LeaderboardEntryEntity, UUID> {
    List<LeaderboardEntryEntity> findBySessionIdOrderByRank(UUID sessionId);
}
