package com.ablework.ablework.repository;

import com.ablework.ablework.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByEmployerId(Long employerId);
}