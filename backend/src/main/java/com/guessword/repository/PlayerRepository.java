package com.guessword.repository;

import com.guessword.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerRepository extends JpaRepository<Player, Long> {
    Optional<Player> findByPlayerId(String playerId);
    List<Player> findByTotalWinsGreaterThanOrderByTotalWinsDesc(Integer minWins);
    List<Player> findTop20ByTotalWinsGreaterThanOrderByTotalWinsDesc(Integer minWins);
}
