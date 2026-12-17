package com.ablework.ablework.service;

import com.ablework.ablework.entity.Notification;
import com.ablework.ablework.entity.User;
import com.ablework.ablework.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class NotificationService {
    private final NotificationRepository repo;

    public NotificationService(NotificationRepository repo) {
        this.repo = repo;
    }

    public void notify(User user, String message) {
        Notification n = new Notification();
        n.setUser(user);
        n.setMessage(message);
        repo.save(n);
    }

    public List<Notification> getFor(User user) {
        return repo.findByUserOrderByCreatedAtDesc(user);
    }

    public long unreadCount(User user) {
        return repo.countByUserAndSeenFalse(user);
    }

    public void markAllSeen(User user) {
        List<Notification> list = repo.findByUserOrderByCreatedAtDesc(user);
        for (Notification n : list) n.setSeen(true);
        repo.saveAll(list);
    }
}