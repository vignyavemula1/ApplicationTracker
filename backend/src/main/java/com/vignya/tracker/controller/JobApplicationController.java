package com.vignya.tracker.controller;

import com.vignya.tracker.dto.JobApplicationRequest;
import com.vignya.tracker.dto.JobApplicationResponse;
import com.vignya.tracker.dto.StatsResponse;
import com.vignya.tracker.dto.StatusUpdateRequest;
import com.vignya.tracker.entity.ApplicationStatus;
import com.vignya.tracker.security.CurrentUser;
import com.vignya.tracker.service.JobApplicationService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** The logged-in user's applications. The user comes from the verified login token. */
@RestController
@RequestMapping("/api/applications")
public class JobApplicationController {

    private final JobApplicationService service;

    public JobApplicationController(JobApplicationService service) {
        this.service = service;
    }

    // GET /api/applications?status=APPLIED&q=java
    @GetMapping
    public List<JobApplicationResponse> list(@AuthenticationPrincipal Jwt jwt,
                                             @RequestParam(required = false) ApplicationStatus status,
                                             @RequestParam(required = false) String q) {
        return service.findAll(CurrentUser.id(jwt), status, q);
    }

    @GetMapping("/stats")
    public StatsResponse stats(@AuthenticationPrincipal Jwt jwt) {
        return service.stats(CurrentUser.id(jwt));
    }

    @GetMapping("/{id}")
    public JobApplicationResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.findById(CurrentUser.id(jwt), id);
    }

    @PostMapping
    public ResponseEntity<JobApplicationResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                         @Valid @RequestBody JobApplicationRequest request) {
        JobApplicationResponse created = service.create(CurrentUser.id(jwt), request);
        return ResponseEntity.created(URI.create("/api/applications/" + created.id())).body(created);
    }

    /** Body: a JSON array of applications, the same shape the Export button downloads. */
    @PostMapping("/import")
    public Map<String, Integer> importAll(@AuthenticationPrincipal Jwt jwt,
                                          @RequestBody List<JobApplicationRequest> requests) {
        return Map.of("imported", service.importAll(CurrentUser.id(jwt), requests));
    }

    @PutMapping("/{id}")
    public JobApplicationResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                         @Valid @RequestBody JobApplicationRequest request) {
        return service.update(CurrentUser.id(jwt), id, request);
    }

    @PatchMapping("/{id}/status")
    public JobApplicationResponse updateStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                               @Valid @RequestBody StatusUpdateRequest request) {
        return service.updateStatus(CurrentUser.id(jwt), id, request.status());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.delete(CurrentUser.id(jwt), id);
        return ResponseEntity.noContent().build();
    }
}
