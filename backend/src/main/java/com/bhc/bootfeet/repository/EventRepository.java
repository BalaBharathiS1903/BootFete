package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Event;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {

    @EntityGraph(attributePaths = {"rounds", "rounds.venue", "eventHead"})
    List<Event> findByIsOpenTrueOrderByTitleAsc();

    @EntityGraph(attributePaths = {"rounds", "rounds.venue", "eventHead"})
    List<Event> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = {"rounds", "rounds.venue", "eventHead"})
    Optional<Event> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"rounds", "rounds.venue", "eventHead"})
    @Query("SELECT e FROM Event e WHERE e.id IN :ids")
    List<Event> findAllWithRoundsByIdIn(@Param("ids") List<Long> ids);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<Event> findLockedById(Long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = (select r.event.id from Registration r where r.id = :id)")
    Optional<Event> lockForRegistration(@Param("id") Long id);

    Optional<Event> findByTitleIgnoreCase(String title);

    Optional<Event> findByEventHeadId(Long eventHeadUserId);

}
