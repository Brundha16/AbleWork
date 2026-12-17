package com.ablework.ablework.repository;

import com.ablework.ablework.entity.JobSeeker;
import com.ablework.ablework.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface JobSeekerRepository extends JpaRepository<JobSeeker, Long> {
    Optional<JobSeeker> findByUserId(Long userId);
    Optional<JobSeeker> findByUser(User user);
}