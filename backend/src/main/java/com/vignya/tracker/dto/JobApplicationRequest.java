package com.vignya.tracker.dto;

import com.vignya.tracker.entity.ApplicationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Data the client sends to create or update an application. */
public record JobApplicationRequest(
        @NotBlank(message = "Company is required") @Size(max = 120) String company,
        @NotBlank(message = "Role is required") @Size(max = 120) String role,
        @Size(max = 120) String location,
        @Size(max = 500) String jobLink,
        @Size(max = 80) String resumeUsed,
        @NotNull(message = "Status is required") ApplicationStatus status,
        LocalDate appliedDate, // checked in the service (allows for time zones ahead of the server)
        LocalDate deadline,
        @Size(max = 1000) String notes
) {}
