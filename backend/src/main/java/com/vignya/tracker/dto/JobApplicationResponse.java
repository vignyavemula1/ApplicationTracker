package com.vignya.tracker.dto;

import com.vignya.tracker.entity.ApplicationStatus;
import com.vignya.tracker.entity.JobApplication;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Data the API sends back to the client. */
public record JobApplicationResponse(
        Long id,
        String company,
        String role,
        String location,
        String jobLink,
        String resumeUsed,
        ApplicationStatus status,
        LocalDate appliedDate,
        LocalDate deadline,
        String notes,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static JobApplicationResponse from(JobApplication a) {
        return new JobApplicationResponse(a.getId(), a.getCompany(), a.getRole(), a.getLocation(),
                a.getJobLink(), a.getResumeUsed(), a.getStatus(), a.getAppliedDate(), a.getDeadline(), a.getNotes(),
                a.getCreatedAt(), a.getUpdatedAt());
    }
}
