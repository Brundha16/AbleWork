package com.ablework.ablework.dto;

public record RegisterRequest(String email, String password, String role,
                              String name, String phone,
                              String disabilityType, String accommodationNeeds,
                              String education, String skills) {}