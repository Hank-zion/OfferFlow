package com.offerflow.api.interview;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InterviewRepository extends JpaRepository<Interview, Long> {

    List<Interview> findByApplicationIdOrderByRoundNumberAsc(Long applicationId);

    List<Interview> findByApplicationIdIn(List<Long> applicationIds);

    boolean existsByApplicationIdAndRoundNumber(Long applicationId, Integer roundNumber);

    boolean existsByApplicationIdAndRoundNumberAndIdNot(Long applicationId, Integer roundNumber, Long id);

    /**
     * Deletes the interview records of one application in a single statement. The MySQL schema
     * already declares {@code ON DELETE CASCADE}; doing it here keeps the behaviour identical on
     * databases without that constraint (for example the H2 test database).
     */
    @Modifying
    @Query("delete from Interview interview where interview.applicationId = :applicationId")
    int deleteAllByApplicationId(@Param("applicationId") Long applicationId);
}
