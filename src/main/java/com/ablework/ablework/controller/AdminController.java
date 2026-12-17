package com.ablework.ablework.controller;

import com.ablework.ablework.entity.Employer;
import com.ablework.ablework.entity.Job;
import com.ablework.ablework.repository.JobRepository;
import com.ablework.ablework.repository.UserRepository;
import com.ablework.ablework.entity.User;
import com.ablework.ablework.repository.EmployerRepository;
import com.ablework.ablework.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final EmployerRepository employerRepo;
    private final NotificationService notifications;
    private final JobRepository jobRepo;
    private final UserRepository userRepo;

    public AdminController(EmployerRepository employerRepo, NotificationService notifications,
            JobRepository jobRepo, UserRepository userRepo) {
this.employerRepo = employerRepo;
this.notifications = notifications;
this.jobRepo = jobRepo;
this.userRepo = userRepo;
}
    @GetMapping("/employers")
    public List<Map<String, Object>> employers(@RequestParam(required = false) Boolean verified) {
        List<Employer> list = (verified == null)
            ? employerRepo.findAll() : employerRepo.findByVerified(verified);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Employer e : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("companyName", e.getCompanyName());
            m.put("phone", e.getPhone());
            m.put("email", e.getUser().getEmail());
            m.put("verified", e.isVerified());
            out.add(m);
        }
        return out;
    }

    @PutMapping("/employers/{id}/decision")
    public ResponseEntity<?> decide(@PathVariable Long id, @RequestParam boolean approve) {
        Employer e = employerRepo.findById(id).orElse(null);
        if (e == null) return ResponseEntity.notFound().build();
        User u = e.getUser();
        e.setVerified(approve);
        employerRepo.save(e);
        notifications.notify(u, approve
            ? "Your employer account has been approved. You can now post jobs."
            : "Your employer account was rejected. Please contact the admin.");
        return ResponseEntity.ok(Map.of("status", approve ? "approved" : "rejected"));
    }
    
    @GetMapping("/jobs")
    public List<Map<String, Object>> jobs(@RequestParam(required = false) Boolean approved) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Job j : jobRepo.findAll()) {
            if (approved != null && j.isApproved() != approved) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", j.getId());
            m.put("title", j.getTitle());
            m.put("company", j.getEmployer().getCompanyName());
            m.put("location", j.getLocation());
            m.put("approved", j.isApproved());
            m.put("active", j.isActive());
            out.add(m);
        }
        return out;
    }

    @PutMapping("/jobs/{id}/decision")
    public ResponseEntity<?> decideJob(@PathVariable Long id, @RequestParam boolean approve) {
        Job j = jobRepo.findById(id).orElse(null);
        if (j == null) return ResponseEntity.notFound().build();
        j.setApproved(approve);
        jobRepo.save(j);
        notifications.notify(j.getEmployer().getUser(), approve
            ? "Your job \"" + j.getTitle() + "\" has been approved and is now visible."
            : "Your job \"" + j.getTitle() + "\" was rejected by the admin.");
        return ResponseEntity.ok(Map.of("status", approve ? "approved" : "rejected"));
    }

    @GetMapping("/users")
    public List<Map<String, Object>> users() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (User u : userRepo.findAll()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("email", u.getEmail());
            m.put("role", u.getRole());
            m.put("enabled", u.isEnabled());
            out.add(m);
        }
        return out;
    }

    @PutMapping("/users/{id}/enabled")
    public ResponseEntity<?> setEnabled(@PathVariable Long id, @RequestParam boolean value) {
        User u = userRepo.findById(id).orElse(null);
        if (u == null) return ResponseEntity.notFound().build();
        if (u.getRole() == com.ablework.ablework.entity.Role.ADMIN)
            return ResponseEntity.badRequest().body(Map.of("error", "Cannot disable an admin"));
        u.setEnabled(value);
        userRepo.save(u);
        return ResponseEntity.ok(Map.of("status", value ? "enabled" : "disabled"));
    }
}