package com.ablework.ablework.repository;

import com.ablework.ablework.entity.Employer;
import com.ablework.ablework.entity.Job;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface JobRepository extends JpaRepository<Job, Long> {

    List<Job> findByEmployerAndActiveTrueOrderByPostedDateDesc(Employer employer);

    @Query("""
        SELECT DISTINCT j FROM Job j LEFT JOIN j.accommodations a
        WHERE j.approved = true AND j.active = true
        AND (:keyword IS NULL
             OR LOWER(j.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
             OR LOWER(j.requiredSkills) LIKE LOWER(CONCAT('%', :keyword, '%')))
        AND (:suitableFor IS NULL OR j.suitableFor = 'Any'
             OR j.suitableFor LIKE CONCAT('%', :suitableFor, '%'))
        AND (:workMode IS NULL OR j.workMode = :workMode)
        AND (:category IS NULL OR j.category = :category)
        AND (:location IS NULL OR LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%')))
        AND (:accId IS NULL OR a.id = :accId)
        ORDER BY j.postedDate DESC
        """)
    List<Job> search(@Param("keyword") String keyword,
                     @Param("suitableFor") String suitableFor,
                     @Param("workMode") String workMode,
                     @Param("category") String category,
                     @Param("location") String location,
                     @Param("accId") Long accId);
}