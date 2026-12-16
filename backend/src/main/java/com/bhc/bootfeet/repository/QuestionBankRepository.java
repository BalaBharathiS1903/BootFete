package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.QuestionBank;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface QuestionBankRepository extends JpaRepository<QuestionBank, Long> {
    @Query("SELECT qb FROM QuestionBank qb JOIN FETCH qb.event JOIN FETCH qb.createdBy WHERE qb.event.id IN :eventIds ORDER BY qb.createdAt DESC")
    List<QuestionBank> findByEventIdInOrderByCreatedAtDesc(@Param("eventIds") List<Long> eventIds);

    @Query("SELECT qb FROM QuestionBank qb JOIN FETCH qb.event JOIN FETCH qb.createdBy WHERE qb.event.id = :eventId ORDER BY qb.createdAt DESC")
    List<QuestionBank> findByEventIdOrderByCreatedAtDesc(@Param("eventId") Long eventId);

    @Query("SELECT qb FROM QuestionBank qb JOIN FETCH qb.event JOIN FETCH qb.createdBy WHERE qb.status = :status ORDER BY qb.createdAt DESC")
    List<QuestionBank> findByStatusOrderByCreatedAtDesc(@Param("status") String status);

    @Override
    @Query("SELECT qb FROM QuestionBank qb JOIN FETCH qb.event JOIN FETCH qb.createdBy ORDER BY qb.createdAt DESC")
    List<QuestionBank> findAll();

    long countByStatus(String status);
}
