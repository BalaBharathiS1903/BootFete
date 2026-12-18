package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.TeamMember;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TeamMemberRepository extends JpaRepository<TeamMember, Long> {
    @EntityGraph(attributePaths = {"student"})
    List<TeamMember> findByTeamId(Long teamId);
}
