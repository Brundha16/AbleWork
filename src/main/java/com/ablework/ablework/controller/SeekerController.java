package com.ablework.ablework.controller;

import com.ablework.ablework.entity.Application;
import com.ablework.ablework.entity.ApplicationStatus;
import com.ablework.ablework.entity.ApplicationStatusHistory;
import com.ablework.ablework.entity.Job;
import com.ablework.ablework.entity.JobSeeker;
import com.ablework.ablework.repository.ApplicationRepository;
import com.ablework.ablework.repository.ApplicationStatusHistoryRepository;
import com.ablework.ablework.repository.JobRepository;
import com.ablework.ablework.repository.JobSeekerRepository;
import com.ablework.ablework.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/seeker")
public class SeekerController {

    private final JobSeekerRepository seekerRepo;
    private final JobRepository jobRepo;
    private final ApplicationRepository appRepo;
    private final ApplicationStatusHistoryRepository historyRepo;
    private final NotificationService notificationService;

    public SeekerController(JobSeekerRepository seekerRepo, JobRepository jobRepo, ApplicationRepository appRepo,
                            ApplicationStatusHistoryRepository historyRepo, NotificationService notificationService) {
        this.seekerRepo = seekerRepo;
        this.jobRepo = jobRepo;
        this.appRepo = appRepo;
        this.historyRepo = historyRepo;
        this.notificationService = notificationService;
    }

    private JobSeeker current(HttpSession s) {
        Long uid = (Long) s.getAttribute("userId");
        return seekerRepo.findByUserId(uid).orElseThrow();
    }

    /* ---------- Profile ---------- */

    @GetMapping("/profile")
    public Map<String, Object> profile(HttpSession s) {
        JobSeeker j = current(s);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("fullName", j.getFullName());
        m.put("phone", j.getPhone());
        m.put("disabilityType", j.getDisabilityType());
        m.put("accommodationNeeds", j.getAccommodationNeeds());
        m.put("education", j.getEducation());
        m.put("skills", j.getSkills());
        return m;
    }

    @PutMapping("/profile")
    public Map<String, String> save(@RequestBody Map<String, String> b, HttpSession s) {
        JobSeeker j = current(s);
        j.setFullName(b.get("fullName"));
        j.setPhone(b.get("phone"));
        j.setDisabilityType(b.get("disabilityType"));
        j.setAccommodationNeeds(b.get("accommodationNeeds"));
        j.setEducation(b.get("education"));
        j.setSkills(b.get("skills"));
        seekerRepo.save(j);
        return Map.of("message", "Profile saved");
    }

    /* ---------- Jobs ---------- */

    // All approved, active jobs, marked with "match" and "applied" for this seeker
    @GetMapping("/jobs")
    public List<Map<String, Object>> jobs(HttpSession s) {
        JobSeeker me = current(s);
        String dis = me.getDisabilityType() == null ? "" : me.getDisabilityType().toLowerCase();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Job j : jobRepo.findAll()) {
            if (!j.isApproved() || !j.isActive()) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", j.getId());
            m.put("title", j.getTitle());
            m.put("description", j.getDescription());
            m.put("category", j.getCategory());
            m.put("suitableFor", j.getSuitableFor());
            m.put("location", j.getLocation());
            m.put("workMode", j.getWorkMode());
            m.put("salary", j.getSalary());
            m.put("experienceYears", j.getExperienceYears());
            m.put("requiredSkills", j.getRequiredSkills());
            boolean match = !dis.isEmpty() && j.getSuitableFor() != null
                    && j.getSuitableFor().toLowerCase().contains(dis);
            m.put("match", match);
            m.put("applied", appRepo.existsByJobIdAndJobSeekerId(j.getId(), me.getId()));
            out.add(m);
        }
        return out;
    }

    /* ---------- Apply ---------- */

    @PostMapping("/apply/{jobId}")
    public ResponseEntity<Map<String, String>> apply(@PathVariable Long jobId, HttpSession s) {
        JobSeeker me = current(s);
        Job job = jobRepo.findById(jobId).orElse(null);
        if (job == null || !job.isApproved() || !job.isActive()) {
            return ResponseEntity.badRequest().body(Map.of("message", "This job is not available."));
        }
        if (appRepo.existsByJobIdAndJobSeekerId(jobId, me.getId())) {
            return ResponseEntity.badRequest().body(Map.of("message", "You already applied for this job."));
        }
        Application a = new Application();
        a.setJob(job);
        a.setJobSeeker(me);
        a = appRepo.save(a);

        ApplicationStatusHistory h = new ApplicationStatusHistory();
        h.setApplication(a);
        h.setStatus(ApplicationStatus.APPLIED);
        historyRepo.save(h);

        String who = (me.getFullName() == null || me.getFullName().isBlank()) ? "A job seeker" : me.getFullName();
        notificationService.notify(job.getEmployer().getUser(), who + " applied for your job: " + job.getTitle());

        return ResponseEntity.ok(Map.of("message", "Applied successfully."));
    }

    /* ---------- My applications and timeline ---------- */

    @GetMapping("/applications")
    public List<Map<String, Object>> applications(HttpSession s) {
        JobSeeker me = current(s);
        List<Application> list = new ArrayList<>(appRepo.findByJobSeekerId(me.getId()));
        list.sort((x, y) -> y.getAppliedAt().compareTo(x.getAppliedAt()));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Application a : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("jobTitle", a.getJob().getTitle());
            m.put("location", a.getJob().getLocation());
            m.put("status", a.getStatus().name());
            m.put("appliedAt", a.getAppliedAt().toString());
            out.add(m);
        }
        return out;
    }

    @GetMapping("/applications/{id}/timeline")
    public ResponseEntity<?> timeline(@PathVariable Long id, HttpSession s) {
        JobSeeker me = current(s);
        Application a = appRepo.findById(id).orElse(null);
        if (a == null || !a.getJobSeeker().getId().equals(me.getId())) {
            return ResponseEntity.status(403).body(Map.of("message", "Not allowed."));
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (ApplicationStatusHistory h : historyRepo.findByApplicationIdOrderByChangedAtAsc(id)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("status", h.getStatus().name());
            m.put("changedAt", h.getChangedAt().toString());
            out.add(m);
        }
        return ResponseEntity.ok(out);
    }
}