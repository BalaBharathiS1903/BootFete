package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Student;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    long countByArchivedFalse();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Student> findLockedByEmail(String email);
    Optional<Student> findByRegisterNoIgnoreCase(String registerNo);
    Optional<Student> findByEmailIgnoreCase(String email);
    Optional<Student> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Student s WHERE s.id IN :ids ORDER BY s.id ASC")
    List<Student> findAllByIdInOrderByIdAscForUpdate(@Param("ids") List<Long> ids);
}
