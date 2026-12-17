package com.ablework.ablework.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class RoleInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler)
            throws Exception {
        String path = req.getRequestURI();
        HttpSession s = req.getSession(false);
        String role = (s == null) ? null : (String) s.getAttribute("role");
        Long userId = (s == null) ? null : (Long) s.getAttribute("userId");

        if (role == null) {
            return deny(res, 401, "Please login first");
        }
        if (path.startsWith("/api/admin") && !role.equals("ADMIN")) {
            return deny(res, 403, "Admin only");
        }
        if (path.startsWith("/api/employer") && !role.equals("EMPLOYER")) {
            return deny(res, 403, "Employer only");
        }
        if (path.startsWith("/api/seeker") && !role.equals("JOB_SEEKER")) {
            return deny(res, 403, "Job seeker only");
        }
        // Notifications: a user may only open their own
        if (path.startsWith("/api/notifications/")) {
            String[] parts = path.split("/");   // ["", "api", "notifications", "{id}", ...]
            if (parts.length > 3 && !parts[3].equals(String.valueOf(userId))) {
                return deny(res, 403, "Not your notifications");
            }
        }
        return true;
    }

    private boolean deny(HttpServletResponse res, int code, String msg) throws Exception {
        res.setStatus(code);
        res.setContentType("application/json");
        res.getWriter().write("{\"error\":\"" + msg + "\"}");
        return false;
    }
}