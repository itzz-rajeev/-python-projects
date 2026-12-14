package com.bibleauction.persistence.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.bibleauction.persistence.entity.GameRoomEntity;

public interface GameRoomRepository extends JpaRepository<GameRoomEntity, UUID> {
    @Modifying
    @Query("update GameRoomEntity r set r.status = 'CLOSED', r.closedAt = CURRENT_TIMESTAMP where r.closedAt is null")
    int closeAllOpen();
}
