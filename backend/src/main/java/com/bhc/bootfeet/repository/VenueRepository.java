package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Venue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VenueRepository extends JpaRepository<Venue, Long> {
    Optional<Venue> findByNameIgnoreCase(String name);
    List<Venue> findAllByOrderByNameAsc();
}
