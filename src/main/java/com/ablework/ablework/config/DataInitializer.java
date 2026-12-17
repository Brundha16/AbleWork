package com.ablework.ablework.config;

import com.ablework.ablework.entity.*;
import com.ablework.ablework.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {
    private final UserRepository userRepo;
    private final AccommodationRepository accRepo;
    private final PasswordEncoder encoder;

    @Value("${app.admin.email}")
    private String adminEmail;
    @Value("${app.admin.password}")
    private String adminPassword;

    public DataInitializer(UserRepository userRepo, AccommodationRepository accRepo,
                           PasswordEncoder encoder) {
        this.userRepo = userRepo;
        this.accRepo = accRepo;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        // Create the admin if missing, or refresh its password on every start,
        // so every team member's laptop ends up with the same admin login.
        User admin = userRepo.findByEmail(adminEmail).orElse(null);
        if (admin == null) {
            admin = new User();
            admin.setEmail(adminEmail);
            admin.setRole(Role.ADMIN);
        }
        admin.setPassword(encoder.encode(adminPassword));
        admin.setEnabled(true);
        userRepo.save(admin);

        if (accRepo.count() == 0) {
            for (String n : new String[]{"Ramp", "Accessible restroom",
                                         "Assistive software", "Work from home"}) {
                Accommodation a = new Accommodation();
                a.setName(n);
                accRepo.save(a);
            }
        }
    }
}