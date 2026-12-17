package com.ablework.ablework.controller;

import com.ablework.ablework.entity.Accommodation;
import com.ablework.ablework.entity.Job;
import com.ablework.ablework.repository.AccommodationRepository;
import com.ablework.ablework.repository.JobRepository;
import com.ablework.ablework.service.JobMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
public class JobController {
    private final JobRepository jobRepo;
    private final AccommodationRepository accRepo;
    private final JobMapper mapper;

    public JobController(JobRepository jobRepo, AccommodationRepository accRepo, JobMapper mapper) {
        this.jobRepo = jobRepo;
        this.accRepo = accRepo;
        this.mapper = mapper;
    }

    private String clean(String v) { return (v == null || v.isBlank()) ? null : v.trim(); }

    @GetMapping("/api/jobs")
    public List<Map<String, Object>> search(@RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String suitableFor,
                                            @RequestParam(required = false) String workMode,
                                            @RequestParam(required = false) String category,
                                            @RequestParam(required = false) String location,
                                            @RequestParam(required = false) Long accommodationId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Job j : jobRepo.search(clean(keyword), clean(suitableFor), clean(workMode),
                                    clean(category), clean(location), accommodationId))
            out.add(mapper.toMap(j));
        return out;
    }

    @GetMapping("/api/jobs/{id}")
    public ResponseEntity<?> one(@PathVariable Long id) {
        Job j = jobRepo.findById(id).orElse(null);
        if (j == null || !j.isApproved() || !j.isActive())
            return ResponseEntity.notFound().build();
        return ResponseEntity.ok(mapper.toMap(j));
    }

    @GetMapping("/api/accommodations")
    public List<Map<String, Object>> accommodations() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Accommodation a : accRepo.findAll())
            out.add(Map.of("id", a.getId(), "name", a.getName()));
        return out;
    }
}