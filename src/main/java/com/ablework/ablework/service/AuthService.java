package com.ablework.ablework.service;

import com.ablework.ablework.dto.ForgotPasswordRequest;
import com.ablework.ablework.dto.LoginRequest;
import com.ablework.ablework.dto.RegisterRequest;
import com.ablework.ablework.entity.*;
import com.ablework.ablework.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository userRepo;
    private final JobSeekerRepository seekerRepo;
    private final EmployerRepository employerRepo;
    private final PasswordEncoder encoder;

    public AuthService(UserRepository userRepo, JobSeekerRepository seekerRepo,
                       EmployerRepository employerRepo, PasswordEncoder encoder) {
        this.userRepo = userRepo;
        this.seekerRepo = seekerRepo;
        this.employerRepo = employerRepo;
        this.encoder = encoder;
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }

    @Transactional
    public User register(RegisterRequest r) {
        String email = clean(r.email()).toLowerCase();
        if (email.isEmpty() || r.password() == null || r.password().isEmpty()) {
            throw new IllegalArgumentException("Please fill in name, email and password");
        }
        if (r.password().length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }
        if (userRepo.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered");
        }
        Role role = Role.valueOf(r.role().toUpperCase());
        if (role == Role.ADMIN) {
            throw new IllegalArgumentException("Cannot register as admin");
        }
        User u = new User();
        u.setEmail(email);
        u.setPassword(encoder.encode(r.password()));
        u.setRole(role);
        userRepo.save(u);

        if (role == Role.JOB_SEEKER) {
            JobSeeker s = new JobSeeker();
            s.setUser(u);
            s.setFullName(r.name());
            s.setPhone(r.phone());
            s.setDisabilityType(clean(r.disabilityType()));
            s.setAccommodationNeeds(clean(r.accommodationNeeds()));
            s.setEducation(clean(r.education()));
            s.setSkills(clean(r.skills()));
            seekerRepo.save(s);
        } else {
            Employer e = new Employer();
            e.setUser(u);
            e.setCompanyName(r.name());
            e.setPhone(r.phone());
            employerRepo.save(e);
        }
        return u;
    }

    public User login(LoginRequest r) {
        String email = clean(r.email()).toLowerCase();
        User u = userRepo.findByEmail(email)
            .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));
        if (!encoder.matches(r.password(), u.getPassword()) || !u.isEnabled()) {
            throw new IllegalArgumentException("Invalid email or password");
        }
        return u;
    }

    @Transactional
    public void resetPassword(ForgotPasswordRequest r) {
        String email = clean(r.getEmail()).toLowerCase();
        String phone = clean(r.getPhone()).replaceAll("\\D", "");
        String newPass = r.getNewPassword() == null ? "" : r.getNewPassword();

        if (email.isEmpty() || phone.isEmpty() || newPass.isEmpty()) {
            throw new IllegalArgumentException("Please give your email, phone number and new password");
        }
        if (newPass.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }

        User u = userRepo.findByEmail(email).orElse(null);
        String saved = "";
        if (u != null) {
            if (u.getRole() == Role.JOB_SEEKER) {
                saved = seekerRepo.findByUser(u).map(JobSeeker::getPhone).orElse("");
            } else if (u.getRole() == Role.EMPLOYER) {
                saved = employerRepo.findByUser(u).map(Employer::getPhone).orElse("");
            }
        }
        saved = saved == null ? "" : saved.replaceAll("\\D", "");

        if (u == null || saved.isEmpty() || !saved.equals(phone)) {
            throw new IllegalArgumentException("Email and phone number do not match");
        }
        u.setPassword(encoder.encode(newPass));
        userRepo.save(u);
    }
}