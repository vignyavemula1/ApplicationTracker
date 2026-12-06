package com.vignya.tracker.service;

import com.vignya.tracker.dto.JobApplicationRequest;
import com.vignya.tracker.dto.JobApplicationResponse;
import com.vignya.tracker.dto.StatsResponse;
import com.vignya.tracker.entity.AppUser;
import com.vignya.tracker.entity.ApplicationStatus;
import com.vignya.tracker.entity.JobApplication;
import com.vignya.tracker.exception.ApiException;
import com.vignya.tracker.exception.ResourceNotFoundException;
import com.vignya.tracker.repository.JobApplicationRepository;
import com.vignya.tracker.repository.UserRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Business rules for applications. Every method works only on the given user's records. */
@Service
public class JobApplicationService {

    private static final Logger log = LoggerFactory.getLogger(JobApplicationService.class);

    /** Upper limits that keep one account from filling a free database. */
    public static final int MAX_PER_USER = 2000;
    public static final int MAX_IMPORT = 1000;

    private final JobApplicationRepository repository;
    private final UserRepository users;
    private final Validator validator;

    public JobApplicationService(JobApplicationRepository repository, UserRepository users, Validator validator) {
        this.repository = repository;
        this.users = users;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    public List<JobApplicationResponse> findAll(Long userId, ApplicationStatus status, String query) {
        List<JobApplication> result;
        if (query != null && !query.isBlank()) {
            result = repository.search(userId, query.trim());
            if (status != null) {
                result = result.stream().filter(a -> a.getStatus() == status).toList();
            }
        } else if (status != null) {
            result = repository.findByOwner_IdAndStatusOrderByUpdatedAtDesc(userId, status);
        } else {
            result = repository.findByOwner_IdOrderByUpdatedAtDesc(userId);
        }
        return result.stream().map(JobApplicationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public JobApplicationResponse findById(Long userId, Long id) {
        return JobApplicationResponse.from(getOrThrow(userId, id));
    }

    @Transactional
    public JobApplicationResponse create(Long userId, JobApplicationRequest request) {
        checkDates(request, null);
        if (repository.countByOwner_Id(userId) >= MAX_PER_USER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You have reached the limit of " + MAX_PER_USER + " applications.");
        }
        JobApplication app = new JobApplication();
        app.setOwner(owner(userId));
        apply(app, request);
        JobApplication saved = repository.save(app);
        log.info("User {} created application {}", userId, saved.getId());
        return JobApplicationResponse.from(saved);
    }

    /**
     * Adds many applications at once (from an exported JSON file).
     * All rows are checked first, so either every row is imported or none.
     */
    @Transactional
    public int importAll(Long userId, List<JobApplicationRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The file has no applications in it.");
        }
        if (requests.size() > MAX_IMPORT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can import up to " + MAX_IMPORT + " applications at a time.");
        }
        if (repository.countByOwner_Id(userId) + requests.size() > MAX_PER_USER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This import would go over the limit of " + MAX_PER_USER + " applications.");
        }
        for (int i = 0; i < requests.size(); i++) {
            JobApplicationRequest r = requests.get(i);
            if (r == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Row " + (i + 1) + " is empty.");
            }
            Set<ConstraintViolation<JobApplicationRequest>> violations = validator.validate(r);
            if (!violations.isEmpty()) {
                ConstraintViolation<JobApplicationRequest> first = violations.stream()
                        .min(Comparator.comparing(v -> v.getPropertyPath().toString())).get();
                throw new ApiException(HttpStatus.BAD_REQUEST, "Row " + (i + 1) + ": " + first.getMessage());
            }
            checkDates(r, i + 1);
        }
        AppUser owner = owner(userId);
        List<JobApplication> apps = new ArrayList<>();
        for (JobApplicationRequest r : requests) {
            JobApplication app = new JobApplication();
            app.setOwner(owner);
            apply(app, r);
            apps.add(app);
        }
        repository.saveAll(apps);
        log.info("User {} imported {} applications", userId, apps.size());
        return apps.size();
    }

    @Transactional
    public JobApplicationResponse update(Long userId, Long id, JobApplicationRequest request) {
        checkDates(request, null);
        JobApplication app = getOrThrow(userId, id);
        apply(app, request);
        return JobApplicationResponse.from(repository.save(app));
    }

    @Transactional
    public JobApplicationResponse updateStatus(Long userId, Long id, ApplicationStatus status) {
        JobApplication app = getOrThrow(userId, id);
        app.setStatus(status);
        if (status == ApplicationStatus.APPLIED && app.getAppliedDate() == null) {
            app.setAppliedDate(LocalDate.now());
        }
        return JobApplicationResponse.from(repository.save(app));
    }

    @Transactional
    public void delete(Long userId, Long id) {
        repository.delete(getOrThrow(userId, id));
    }

    @Transactional(readOnly = true)
    public StatsResponse stats(Long userId) {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ApplicationStatus s : ApplicationStatus.values()) {
            byStatus.put(s.name(), repository.countByOwner_IdAndStatus(userId, s));
        }
        return new StatsResponse(repository.countByOwner_Id(userId), byStatus);
    }

    /** Another user's id looks exactly like a missing one (404), so ids reveal nothing. */
    private JobApplication getOrThrow(Long userId, Long id) {
        return repository.findByIdAndOwner_Id(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Application with id " + id + " not found"));
    }

    private AppUser owner(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please log in again."));
    }

    /**
     * The applied date may not be in the future. One day of slack allows for users
     * whose local date is ahead of the server's (the server runs on UTC; India is UTC+5:30).
     */
    private static void checkDates(JobApplicationRequest r, Integer row) {
        if (r.appliedDate() != null && r.appliedDate().isAfter(LocalDate.now(ZoneOffset.UTC).plusDays(1))) {
            String msg = "Applied date cannot be in the future";
            if (row != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Row " + row + ": " + msg);
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "Validation failed", Map.of("appliedDate", msg));
        }
    }

    private void apply(JobApplication app, JobApplicationRequest r) {
        app.setCompany(r.company().trim());
        app.setRole(r.role().trim());
        app.setLocation(blankToNull(r.location()));
        app.setJobLink(blankToNull(r.jobLink()));
        app.setResumeUsed(blankToNull(r.resumeUsed()));
        app.setStatus(r.status());
        app.setAppliedDate(r.appliedDate());
        app.setDeadline(r.deadline());
        app.setNotes(blankToNull(r.notes()));
        if (r.status() == ApplicationStatus.APPLIED && r.appliedDate() == null) {
            app.setAppliedDate(LocalDate.now());
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
