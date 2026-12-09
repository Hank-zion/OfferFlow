package com.offerflow.api.calendar;

import com.offerflow.api.application.JobApplication;
import com.offerflow.api.application.JobApplicationRepository;
import com.offerflow.api.interview.Interview;
import com.offerflow.api.interview.InterviewRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CalendarService {

    private static final DateTimeFormatter ICS_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter ICS_DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter ICS_STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private final JobApplicationRepository applications;
    private final InterviewRepository interviews;

    public CalendarService(JobApplicationRepository applications, InterviewRepository interviews) {
        this.applications = applications;
        this.interviews = interviews;
    }

    /**
     * Exports the current user's follow-up dates and interview appointments as an iCalendar file.
     * Follow-ups are all-day events; interviews keep their local date-time (floating time).
     */
    @Transactional(readOnly = true)
    public String build(Long userId) {
        List<JobApplication> userApplications = applications.findByUserId(userId);
        Map<Long, JobApplication> applicationById = userApplications.stream()
                .collect(Collectors.toMap(JobApplication::getId, Function.identity()));
        Map<Long, List<Interview>> interviewsByApplication = userApplications.isEmpty()
                ? Map.of()
                : interviews.findByApplicationIdIn(userApplications.stream().map(JobApplication::getId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(Interview::getApplicationId));

        StringBuilder calendar = new StringBuilder();
        line(calendar, "BEGIN:VCALENDAR");
        line(calendar, "VERSION:2.0");
        line(calendar, "PRODID:-//OfferFlow//Job Application Tracker//CN");
        line(calendar, "CALSCALE:GREGORIAN");
        line(calendar, "METHOD:PUBLISH");
        line(calendar, "X-WR-CALNAME:OfferFlow 求职日程");

        String stamp = ICS_STAMP.format(Instant.now());
        for (JobApplication application : userApplications) {
            if (application.getNextActionAt() != null) {
                appendFollowUp(calendar, application, stamp);
            }
        }
        for (Map.Entry<Long, List<Interview>> entry : interviewsByApplication.entrySet()) {
            JobApplication application = applicationById.get(entry.getKey());
            if (application == null) continue;
            for (Interview interview : entry.getValue()) {
                if (interview.getInterviewedAt() != null) {
                    appendInterview(calendar, application, interview, stamp);
                }
            }
        }

        line(calendar, "END:VCALENDAR");
        return calendar.toString();
    }

    private void appendFollowUp(StringBuilder calendar, JobApplication application, String stamp) {
        LocalDate date = application.getNextActionAt();
        line(calendar, "BEGIN:VEVENT");
        line(calendar, "UID:offerflow-followup-" + application.getId() + "@offerflow.local");
        line(calendar, "DTSTAMP:" + stamp);
        line(calendar, "DTSTART;VALUE=DATE:" + ICS_DATE.format(date));
        line(calendar, "DTEND;VALUE=DATE:" + ICS_DATE.format(date.plusDays(1)));
        line(calendar, "SUMMARY:" + escape("跟进：" + application.getCompany() + " - " + application.getPosition()));
        String action = application.getNextAction() == null || application.getNextAction().isBlank()
                ? "查看投递记录并安排下一步"
                : application.getNextAction();
        line(calendar, "DESCRIPTION:" + escape(action));
        line(calendar, "END:VEVENT");
    }

    private void appendInterview(StringBuilder calendar, JobApplication application, Interview interview,
                                 String stamp) {
        line(calendar, "BEGIN:VEVENT");
        line(calendar, "UID:offerflow-interview-" + interview.getId() + "@offerflow.local");
        line(calendar, "DTSTAMP:" + stamp);
        line(calendar, "DTSTART:" + ICS_DATE_TIME.format(interview.getInterviewedAt()));
        line(calendar, "DURATION:PT1H");
        line(calendar, "SUMMARY:" + escape("面试：" + application.getCompany() + " - "
                + application.getPosition() + "（第 " + interview.getRoundNumber() + " 轮）"));
        line(calendar, "DESCRIPTION:" + escape("结果：" + resultLabel(interview.getResult())));
        line(calendar, "END:VEVENT");
    }

    private static String resultLabel(com.offerflow.api.interview.InterviewResult result) {
        return switch (result) {
            case PASSED -> "通过";
            case FAILED -> "未通过";
            default -> "待定";
        };
    }

    private static String escape(String value) {
        return value
                .replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\r", "\\n");
    }

    private static void line(StringBuilder calendar, String value) {
        calendar.append(value).append("\r\n");
    }
}
