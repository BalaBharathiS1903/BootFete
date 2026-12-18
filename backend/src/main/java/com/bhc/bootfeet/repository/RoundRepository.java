package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Round;
import com.bhc.bootfeet.entity.RoundType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoundRepository extends JpaRepository<Round, Long> {

    @EntityGraph(attributePaths = {"event", "venue"})
    List<Round> findAllByOrderByRoundDateAscStartTimeAsc();

    @EntityGraph(attributePaths = {"venue"})
    List<Round> findByEventIdOrderByRoundDateAscStartTimeAsc(Long eventId);

    Optional<Round> findByEventIdAndRoundType(Long eventId, RoundType roundType);

    boolean existsByVenueId(Long venueId);
}
