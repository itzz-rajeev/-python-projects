package com.bibleauction.persistence.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bibleauction.persistence.entity.AnswerEntity;

public interface AnswerRepository extends JpaRepository<AnswerEntity, UUID> {
}
