package com.vignya.tracker.repository;

import com.vignya.tracker.entity.ApplicationStatus;
import com.vignya.tracker.entity.JobApplication;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Every query is scoped to one owner, so users can never read each other's data. */
public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    List<JobApplication> findByOwner_IdOrderByUpdatedAtDesc(Long ownerId);

    List<JobApplication> findByOwner_IdAndStatusOrderByUpdatedAtDesc(Long ownerId, ApplicationStatus status);

    Optional<JobApplication> findByIdAndOwner_Id(Long id, Long ownerId);

    long countByOwner_Id(Long ownerId);

    long countByOwner_IdAndStatus(Long ownerId, ApplicationStatus status);

    @Query("""
            SELECT a FROM JobApplication a
            WHERE a.owner.id = :ownerId
              AND (LOWER(a.company) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(a.role) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY a.updatedAt DESC
            """)
    List<JobApplication> search(@Param("ownerId") Long ownerId, @Param("q") String q);

    @Modifying
    @Query("DELETE FROM JobApplication a WHERE a.owner.id = :ownerId")
    int deleteAllByOwnerId(@Param("ownerId") Long ownerId);
}
