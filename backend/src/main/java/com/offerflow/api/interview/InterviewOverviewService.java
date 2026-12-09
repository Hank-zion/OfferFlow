package com.offerflow.api.interview;

import com.offerflow.api.application.JobApplication;
import com.offerflow.api.application.JobApplicationRepository;
import com.offerflow.api.interview.dto.InterviewOverviewResponse;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InterviewOverviewService {

    private final JobApplicationRepository applications;
    private final InterviewRepository interviews;

    public InterviewOverviewService(JobApplicationRepository applications, InterviewRepository interviews) {
        this.applications = applications;
        this.interviews = interviews;
    }

    /**
     * All interview rounds for the current user, with the company/position of their application.
     * Used by the "today" workbench to show upcoming interviews across all applications.
     */
    @Transactional(readOnly = true)
    public List<InterviewOverviewResponse> list(Long userId) {
        List<JobApplication> userApplications = applications.findByUserId(userId);
        if (userApplications.isEmpty()) return List.of();

        Map<Long, JobApplication> applicationById = userApplications.stream()
                .collect(Collectors.toMap(JobApplication::getId, Function.identity()));
        return interviews.findByApplicationIdIn(userApplications.stream().map(JobApplication::getId).toList())
                .stream()
                .filter(interview -> applicationById.containsKey(interview.getApplicationId()))
                .sorted(Comparator.comparing(Interview::getInterviewedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(interview -> InterviewOverviewResponse.from(
                        interview, applicationById.get(interview.getApplicationId())))
                .toList();
    }
}
