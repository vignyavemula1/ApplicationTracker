package com.vignya.tracker.dto;

import com.vignya.tracker.entity.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record StatusUpdateRequest(@NotNull(message = "Status is required") ApplicationStatus status) {}
