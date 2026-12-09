package com.offerflow.api.interview.dto;

import com.offerflow.api.application.ApplicationStatus;
import com.offerflow.api.application.JobApplication;
import com.offerflow.api.interview.Interview;
import com.offerflow.api.interview.InterviewResult;
import java.time.LocalDateTime;

public record InterviewOverviewResponse(
        Long id,
        Long applicationId,
        String company,
        String position,
        ApplicationStatus applicationStatus,
        Integer roundNumber,
        LocalDateTime interviewedAt,
        InterviewResult result,
        String questions,
        String reflection
) {
    public static InterviewOverviewResponse from(Interview interview, JobApplication application) {
        return new InterviewOverviewResponse(
                interview.getId(),
                interview.getApplicationId(),
                application.getCompany(),
                application.getPosition(),
                application.getStatus(),
                interview.getRoundNumber(),
                interview.getInterviewedAt(),
                interview.getResult(),
                interview.getQuestions(),
                interview.getReflection()
        );
    }
}
