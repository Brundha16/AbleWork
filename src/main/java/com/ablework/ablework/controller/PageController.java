package com.ablework.ablework.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {
    @GetMapping("/auth.html")     public String auth()     { return "auth"; }
    @GetMapping("/admin.html")    public String admin()    { return "admin"; }
    @GetMapping("/employer.html") public String employer() { return "employer"; }
    @GetMapping("/jobs.html")     public String jobs()     { return "jobs"; }
    @GetMapping("/seeker.html") public String seeker()     { return "seeker"; }
}