package com.ablework.ablework.dto;

import java.util.List;

public record JobRequest(String title, String description, String category,
                         String suitableFor, String location, String workMode,
                         Double salary, Integer experienceYears, String requiredSkills,
                         List<Long> accommodationIds) {}