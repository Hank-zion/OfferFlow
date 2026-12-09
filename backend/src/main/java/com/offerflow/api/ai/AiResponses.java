package com.offerflow.api.ai;

import java.util.List;

public final class AiResponses {

    private AiResponses() {
    }

    public record AiQuestion(String question, String intent) {
    }

    public record InterviewQuestions(
            String company,
            String position,
            String mode,
            String summary,
            List<AiQuestion> questions,
            List<String> tips
    ) {
    }

    public record ReviewSummary(
            String company,
            String position,
            String mode,
            String summary,
            List<String> strengths,
            List<String> gaps,
            List<String> nextActions
    ) {
    }

    public record FollowUpSuggestion(
            String mode,
            String action,
            int dueInDays,
            String reason
    ) {
    }
}
