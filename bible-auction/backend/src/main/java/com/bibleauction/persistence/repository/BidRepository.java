package com.bibleauction.persistence.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bibleauction.persistence.entity.BidEntity;

public interface BidRepository extends JpaRepository<BidEntity, UUID> {
    List<BidEntity> findByRoundId(UUID roundId);
}
