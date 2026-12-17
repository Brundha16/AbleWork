package com.ablework.ablework.controller;

import com.ablework.ablework.dto.JobRequest;
import com.ablework.ablework.entity.*;
import com.ablework.ablework.repository.*;
import com.ablework.ablework.service.JobMapper;
import com.ablework.ablework.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/employer")
public class EmployerJobController {
    private final JobRepository jobRepo;
    private final EmployerRepository employerRepo;
    private final AccommodationRepository accRepo;
    private final ApplicationRepository appRepo;
    private final JobMapper mapper;
    private final NotificationService notifications;
    private final ApplicationStatusHistoryRepository historyRepo;

    public EmployerJobController(JobRepository jobRepo, EmployerRepository employerRepo,
                                 AccommodationRepository accRepo, ApplicationRepository appRepo,
                                 JobMapper mapper, NotificationService notifications,
                                 ApplicationStatusHistoryRepository historyRepo) {
        this.jobRepo = jobRepo;
        this.employerRepo = employerRepo;
        this.accRepo = accRepo;
        this.appRepo = appRepo;
        this.mapper = mapper;
        this.notifications = notifications;
        this.historyRepo = historyRepo;
    }

    // The logged-in employer, found from the session
    private Employer current(HttpSession s) {
        Long uid = (Long) s.getAttribute("userId");
        return employerRepo.findByUserId(uid).orElseThrow();
    }

    private void fill(Job j, JobRequest r) {
        j.setTitle(r.title());
        j.setDescription(r.description());
        j.setCategory(r.category());
        j.setSuitableFor(r.suitableFor());
        j.setLocation(r.location());
        j.setWorkMode(r.workMode());
        j.setSalary(r.salary());
        j.setExperienceYears(r.experienceYears());
        j.setRequiredSkills(r.requiredSkills());
        Set<Accommodation> set = new HashSet<>();
        if (r.accommodationIds() != null) set.addAll(accRepo.findAllById(r.accommodationIds()));
        j.setAccommodations(set);
    }

    private String validate(JobRequest r) {
        if (r.title() == null || r.title().isBlank()) return "Job title is required";
        if (r.title().length() > 100) return "Job title must be 100 characters or less";
        if (r.salary() != null && r.salary() < 0) return "Salary cannot be negative";
        if (r.experienceYears() != null && r.experienceYears() < 0) return "Experience cannot be negative";
        return null;
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpSession s) {
        Employer e = current(s);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("companyName", e.getCompanyName());
        m.put("verified", e.isVerified());
        return m;
    }

    @GetMapping("/jobs")
    public List<Map<String, Object>> myJobs(HttpSession s) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Job j : jobRepo.findByEmployerAndActiveTrueOrderByPostedDateDesc(current(s)))
            out.add(mapper.toMap(j));
        return out;
    }

    @PostMapping("/jobs")
    public ResponseEntity<?> post(@RequestBody JobRequest r, HttpSession s) {
        Employer e = current(s);
        if (!e.isVerified())
            return ResponseEntity.badRequest().body(Map.of("error", "Your account is not approved by the admin yet"));
        String problem = validate(r);
        if (problem != null)
            return ResponseEntity.badRequest().body(Map.of("error", problem));
        Job j = new Job();
        j.setEmployer(e);
        fill(j, r);
        jobRepo.save(j);
        notifications.notify(e.getUser(), "Your job \"" + j.getTitle() + "\" was submitted and is waiting for admin approval.");
        return ResponseEntity.ok(Map.of("id", j.getId()));
    }

    @PutMapping("/jobs/{id}")
    public ResponseEntity<?> edit(@PathVariable Long id, @RequestBody JobRequest r, HttpSession s) {
        Employer e = current(s);
        Job j = jobRepo.findById(id).orElse(null);
        if (j == null || !j.getEmployer().getId().equals(e.getId()))
            return ResponseEntity.status(404).body(Map.of("error", "Job not found"));
        String problem = validate(r);
        if (problem != null)
            return ResponseEntity.badRequest().body(Map.of("error", problem));
        fill(j, r);
        j.setApproved(false);   // an edited job needs approval again
        jobRepo.save(j);
        return ResponseEntity.ok(Map.of("status", "updated"));
    }

    // "Delete" hides the job but keeps applications, so job seekers keep their history
    @DeleteMapping("/jobs/{id}")
    public ResponseEntity<?> remove(@PathVariable Long id, HttpSession s) {
        Employer e = current(s);
        Job j = jobRepo.findById(id).orElse(null);
        if (j == null || !j.getEmployer().getId().equals(e.getId()))
            return ResponseEntity.status(404).body(Map.of("error", "Job not found"));
        j.setActive(false);
        jobRepo.save(j);
        return ResponseEntity.ok(Map.of("status", "removed"));
    }

    @GetMapping("/jobs/{id}/applicants")
    public ResponseEntity<?> applicants(@PathVariable Long id, HttpSession s) {
        Employer e = current(s);
        Job j = jobRepo.findById(id).orElse(null);
        if (j == null || !j.getEmployer().getId().equals(e.getId()))
            return ResponseEntity.status(404).body(Map.of("error", "Job not found"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Application a : appRepo.findByJob(j)) {
            JobSeeker js = a.getJobSeeker();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("applicationId", a.getId());
            m.put("name", js.getFullName());
            m.put("email", js.getUser().getEmail());
            m.put("phone", js.getPhone());
            m.put("disabilityType", js.getDisabilityType());
            m.put("accommodationNeeds", js.getAccommodationNeeds());
            m.put("education", js.getEducation());
            m.put("skills", js.getSkills());
            m.put("status", a.getStatus());
            m.put("appliedAt", a.getAppliedAt());
            out.add(m);
        }
        return ResponseEntity.ok(out);
    }

    // Employers can only decide: SELECTED or REJECTED
    @GetMapping("/application-statuses")
    public List<String> statuses() {
        return List.of("SELECTED", "REJECTED");
    }

    @PutMapping("/applications/{id}/status")
    public ResponseEntity<?> changeStatus(@PathVariable Long id, @RequestParam String value, HttpSession s) {
        Employer e = current(s);
        Application a = appRepo.findById(id).orElse(null);
        // The application must belong to a job of THIS employer
        if (a == null || !a.getJob().getEmployer().getId().equals(e.getId()))
            return ResponseEntity.status(404).body(Map.of("error", "Application not found"));

        String v = value == null ? "" : value.trim().toUpperCase();
        if (!v.equals("SELECTED") && !v.equals("REJECTED"))
            return ResponseEntity.badRequest().body(Map.of("error", "Status must be SELECTED or REJECTED"));
        ApplicationStatus st = ApplicationStatus.valueOf(v);

        if (a.getStatus() == st)
            return ResponseEntity.ok(Map.of("status", st.name()));

        a.setStatus(st);
        appRepo.save(a);

        ApplicationStatusHistory h = new ApplicationStatusHistory();
        h.setApplication(a);
        h.setStatus(st);
        historyRepo.save(h);

        String title = a.getJob().getTitle();
        String text = st == ApplicationStatus.SELECTED
            ? "You are selected for \"" + title + "\". Congratulations!"
            : "You are rejected for \"" + title + "\".";
        notifications.notify(a.getJobSeeker().getUser(), text);
        return ResponseEntity.ok(Map.of("status", st.name()));
    }

    @GetMapping("/profile")
    public Map<String, Object> getProfile(HttpSession s) {
        Employer e = current(s);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("companyName", e.getCompanyName());
        m.put("contactPerson", e.getContactPerson());
        m.put("phone", e.getPhone());
        m.put("address", e.getAddress());
        m.put("website", e.getWebsite());
        m.put("email", e.getUser().getEmail());
        return m;
    }

    @PutMapping("/profile")
    public ResponseEntity<?> saveProfile(@RequestBody Map<String, String> b, HttpSession s) {
        Employer e = current(s);
        String company = b.getOrDefault("companyName", "").trim();
        String website = b.getOrDefault("website", "").trim();
        String phone = b.getOrDefault("phone", "").trim();

        if (company.isEmpty())
            return ResponseEntity.badRequest().body(Map.of("error", "Company name is required"));
        if (company.length() > 100)
            return ResponseEntity.badRequest().body(Map.of("error", "Company name must be 100 characters or less"));
        if (!phone.isEmpty() && !phone.matches("[0-9+\\- ]{7,15}"))
            return ResponseEntity.badRequest().body(Map.of("error", "Enter a valid phone number"));
        if (!website.isEmpty() && !website.startsWith("http://") && !website.startsWith("https://"))
            return ResponseEntity.badRequest().body(Map.of("error", "Website must start with http:// or https://"));

        e.setCompanyName(company);
        e.setContactPerson(b.getOrDefault("contactPerson", "").trim());
        e.setPhone(phone);
        e.setAddress(b.getOrDefault("address", "").trim());
        e.setWebsite(website);
        employerRepo.save(e);
        return ResponseEntity.ok(Map.of("status", "saved"));
    }
}