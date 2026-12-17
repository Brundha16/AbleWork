package com.ablework.ablework.service;

import com.ablework.ablework.entity.Accommodation;
import com.ablework.ablework.entity.Job;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class JobMapper {
    public Map<String, Object> toMap(Job j) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", j.getId());
        m.put("title", j.getTitle());
        m.put("description", j.getDescription());
        m.put("category", j.getCategory());
        m.put("suitableFor", j.getSuitableFor());
        m.put("location", j.getLocation());
        m.put("workMode", j.getWorkMode());
        m.put("salary", j.getSalary());
        m.put("experienceYears", j.getExperienceYears());
        m.put("requiredSkills", j.getRequiredSkills());
        m.put("postedDate", j.getPostedDate());
        m.put("approved", j.isApproved());
        m.put("company", j.getEmployer().getCompanyName());
        m.put("website", j.getEmployer().getWebsite());
        m.put("contactPerson", j.getEmployer().getContactPerson());
        m.put("employerPhone", j.getEmployer().getPhone());
        List<String> names = new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        for (Accommodation a : j.getAccommodations()) {
            names.add(a.getName());
            ids.add(a.getId());
        }
        m.put("accommodations", names);
        m.put("accommodationIds", ids);
        return m;
    }
}