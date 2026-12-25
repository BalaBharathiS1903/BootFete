package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Team;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TeamRepository extends JpaRepository<Team, Long> {

    long countByArchivedFalse();

    @EntityGraph(attributePaths = {"leader", "members", "members.student"})
    java.util.List<Team> findByArchivedFalseOrderByCreatedAtDescIdDesc();

    @EntityGraph(attributePaths = {"leader", "members", "members.student"})
    Optional<Team> findByAccessToken(String accessToken);

    @EntityGraph(attributePaths = {"leader", "members", "members.student"})
    Optional<Team> findByTeamCodeIgnoreCase(String teamCode);

    @EntityGraph(attributePaths = {"members", "members.student"})
    java.util.List<Team> findByIdIn(java.util.Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Team t WHERE t.id = :id")
    Optional<Team> findByIdForUpdate(@Param("id") Long id);
}
