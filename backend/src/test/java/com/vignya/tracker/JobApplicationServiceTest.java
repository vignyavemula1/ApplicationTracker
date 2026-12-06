package com.vignya.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.vignya.tracker.dto.JobApplicationRequest;
import com.vignya.tracker.dto.JobApplicationResponse;
import com.vignya.tracker.entity.AppUser;
import com.vignya.tracker.entity.ApplicationStatus;
import com.vignya.tracker.entity.JobApplication;
import com.vignya.tracker.exception.ResourceNotFoundException;
import com.vignya.tracker.repository.JobApplicationRepository;
import com.vignya.tracker.repository.UserRepository;
import com.vignya.tracker.service.JobApplicationService;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class JobApplicationServiceTest {

    @Mock private JobApplicationRepository repository;
    @Mock private UserRepository users;
    @Mock private Validator validator;

    private JobApplicationService service;

    @BeforeEach
    void setUp() {
        service = new JobApplicationService(repository, users, validator);
    }

    @Test
    void createSetsOwnerAndAppliedDate() {
        AppUser owner = new AppUser();
        when(users.findById(1L)).thenReturn(Optional.of(owner));
        when(repository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));
        JobApplicationRequest req = new JobApplicationRequest(" Apple ", "Junior Fullstack Engineer",
                "Hyderabad", null, "Apple ETS", ApplicationStatus.APPLIED, null, null, " ");

        JobApplicationResponse res = service.create(1L, req);

        assertThat(res.company()).isEqualTo("Apple");
        assertThat(res.appliedDate()).isEqualTo(LocalDate.now());
        assertThat(res.notes()).isNull();
        ArgumentCaptor<JobApplication> saved = ArgumentCaptor.forClass(JobApplication.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getOwner()).isSameAs(owner);
    }

    @Test
    void findByIdOnlyLooksInsideTheUsersOwnRecords() {
        when(repository.findByIdAndOwner_Id(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(1L, 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void updateStatusChangesStatus() {
        JobApplication app = new JobApplication();
        app.setCompany("NTT DATA");
        app.setRole("Associate SDE");
        app.setStatus(ApplicationStatus.APPLIED);
        when(repository.findByIdAndOwner_Id(1L, 2L)).thenReturn(Optional.of(app));
        when(repository.save(app)).thenReturn(app);

        JobApplicationResponse res = service.updateStatus(2L, 1L, ApplicationStatus.INTERVIEW);

        assertThat(res.status()).isEqualTo(ApplicationStatus.INTERVIEW);
    }
}
