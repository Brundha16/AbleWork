package com.ablework.ablework.repository;

import com.ablework.ablework.entity.Application;
import com.ablework.ablework.entity.Job;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApplicationRepository extends JpaRepository<Application, Long> {
    List<Application> findByJobId(Long jobId);
    List<Application> findByJobSeekerId(Long jobSeekerId);
    List<Application> findByJob(Job job);
    boolean existsByJobIdAndJobSeekerId(Long jobId, Long jobSeekerId);
}