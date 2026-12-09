package com.offerflow.api.application;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobApplicationRepository
        extends JpaRepository<JobApplication, Long>, JpaSpecificationExecutor<JobApplication> {

    /**
     * Counts the current user's applications grouped by status in a single query.
     * The dashboard used to issue one count query per status.
     */
    @Query("""
            select application.status as status, count(application) as total
            from JobApplication application
            where application.userId = :userId
            group by application.status
            """)
    List<StatusCount> countByStatusForUser(@Param("userId") Long userId);

    List<JobApplication> findByUserId(Long userId);

    interface StatusCount {
        ApplicationStatus getStatus();

        long getTotal();
    }
}
