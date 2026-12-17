package com.ablework.ablework.repository;

import com.ablework.ablework.entity.Employer;
import com.ablework.ablework.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EmployerRepository extends JpaRepository<Employer, Long> {
    Optional<Employer> findByUserId(Long userId);
    List<Employer> findByVerified(boolean verified);
    Optional<Employer> findByUser(User user);
}