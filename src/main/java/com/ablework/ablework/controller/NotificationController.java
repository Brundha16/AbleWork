package com.ablework.ablework.controller;

import com.ablework.ablework.entity.Notification;
import com.ablework.ablework.entity.User;
import com.ablework.ablework.repository.UserRepository;
import com.ablework.ablework.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService service;
    private final UserRepository userRepo;

    public NotificationController(NotificationService service, UserRepository userRepo) {
        this.service = service;
        this.userRepo = userRepo;
    }

    @GetMapping("/{userId}")
    public ResponseEntity<?> list(@PathVariable Long userId) {
        User u = userRepo.findById(userId).orElse(null);
        if (u == null) return ResponseEntity.notFound().build();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Notification n : service.getFor(u)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", n.getId());
            m.put("message", n.getMessage());
            m.put("seen", n.isSeen());
            m.put("createdAt", n.getCreatedAt());
            out.add(m);
        }
        return ResponseEntity.ok(out);
    }

    @GetMapping("/{userId}/count")
    public ResponseEntity<?> count(@PathVariable Long userId) {
        User u = userRepo.findById(userId).orElse(null);
        if (u == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(Map.of("unread", service.unreadCount(u)));
    }

    @PutMapping("/{userId}/read")
    public ResponseEntity<?> markRead(@PathVariable Long userId) {
        User u = userRepo.findById(userId).orElse(null);
        if (u == null) return ResponseEntity.notFound().build();
        service.markAllSeen(u);
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}