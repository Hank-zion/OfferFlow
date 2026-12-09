package com.offerflow.api.dashboard;

import com.offerflow.api.application.ApplicationStatus;
import com.offerflow.api.application.JobApplicationRepository;
import com.offerflow.api.application.JobApplicationRepository.StatusCount;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final JobApplicationRepository applications;

    public DashboardService(JobApplicationRepository applications) {
        this.applications = applications;
    }

    /**
     * Builds the dashboard summary with a single grouped query instead of one count query per
     * status. Statuses without records are reported as zero so the response shape stays constant.
     */
    @Transactional(readOnly = true)
    public DashboardSummary summarize(Long userId) {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            byStatus.put(status.name(), 0L);
        }

        long total = 0;
        for (StatusCount count : applications.countByStatusForUser(userId)) {
            byStatus.put(count.getStatus().name(), count.getTotal());
            total += count.getTotal();
        }

        long activeApplications = total - byStatus.get(ApplicationStatus.SAVED.name());
        long offers = byStatus.get(ApplicationStatus.OFFER.name());
        double conversionRate = activeApplications == 0
                ? 0
                : Math.round(offers * 1000.0 / activeApplications) / 10.0;

        return new DashboardSummary(total, byStatus, conversionRate);
    }

    public record DashboardSummary(long total, Map<String, Long> byStatus, double offerConversionRate) {
    }
}
