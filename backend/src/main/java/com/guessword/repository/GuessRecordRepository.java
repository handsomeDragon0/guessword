package com.guessword.repository;

import com.guessword.model.GuessRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GuessRecordRepository extends JpaRepository<GuessRecord, Long> {
    List<GuessRecord> findByGameIdOrderByCreatedAtDesc(Long gameId);
}
