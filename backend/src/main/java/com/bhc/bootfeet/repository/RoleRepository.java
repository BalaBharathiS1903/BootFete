package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Role;
import com.bhc.bootfeet.entity.RoleName;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(RoleName name);
}
