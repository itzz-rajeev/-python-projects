package com.bibleauction.persistence.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bibleauction.persistence.entity.RoomPlayerEntity;

public interface RoomPlayerRepository extends JpaRepository<RoomPlayerEntity, UUID> {
    List<RoomPlayerEntity> findByRoomId(UUID roomId);
}
