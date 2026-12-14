package com.bibleauction.persistence.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bibleauction.persistence.entity.PowerUsageEntity;

public interface PowerUsageRepository extends JpaRepository<PowerUsageEntity, UUID> {
}
