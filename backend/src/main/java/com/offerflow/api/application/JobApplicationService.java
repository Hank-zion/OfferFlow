package com.offerflow.api.application;

import com.offerflow.api.application.dto.ApplicationRequest;
import com.offerflow.api.common.NotFoundException;
import com.offerflow.api.interview.InterviewRepository;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobApplicationService {

    private static final char LIKE_ESCAPE = '\\';

    private final JobApplicationRepository repository;
    private final InterviewRepository interviews;

    public JobApplicationService(JobApplicationRepository repository, InterviewRepository interviews) {
        this.repository = repository;
        this.interviews = interviews;
    }

    @Transactional(readOnly = true)
    public Page<JobApplication> list(Long userId, String keyword, ApplicationStatus status, Pageable pageable) {
        Specification<JobApplication> spec = (root, query, builder) -> builder.equal(root.get("userId"), userId);

        if (status != null) {
            spec = spec.and((root, query, builder) -> builder.equal(root.get("status"), status));
        }

        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + escapeLike(keyword.trim().toLowerCase(Locale.ROOT)) + "%";
            spec = spec.and((root, query, builder) -> builder.or(
                    like(builder, root, "company", pattern),
                    like(builder, root, "position", pattern),
                    like(builder, root, "city", pattern),
                    like(builder, root, "source", pattern)
            ));
        }

        return repository.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public JobApplication get(Long userId, Long id) {
        return repository.findById(id)
                .filter(item -> item.getUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Application not found"));
    }

    @Transactional
    public JobApplication create(Long userId, ApplicationRequest request) {
        validateSalary(request);
        return repository.save(new JobApplication(userId, request.company(), request.position(), request.city(),
                request.source(), request.status(), request.appliedAt(), request.salaryMin(),
                request.salaryMax(), request.note(), trimToNull(request.nextAction()), request.nextActionAt()));
    }

    @Transactional
    public JobApplication update(Long userId, Long id, ApplicationRequest request) {
        validateSalary(request);
        JobApplication item = get(userId, id);
        item.update(request.company(), request.position(), request.city(), request.source(), request.status(),
                request.appliedAt(), request.salaryMin(), request.salaryMax(), request.note(),
                trimToNull(request.nextAction()), request.nextActionAt());
        return repository.save(item);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        JobApplication item = get(userId, id);
        interviews.deleteAllByApplicationId(item.getId());
        repository.delete(item);
    }

    private static Predicate like(jakarta.persistence.criteria.CriteriaBuilder builder,
                                  Root<JobApplication> root,
                                  String field,
                                  String pattern) {
        Expression<String> value = root.get(field);
        return builder.like(builder.lower(value), pattern, LIKE_ESCAPE);
    }

    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private void validateSalary(ApplicationRequest request) {
        if (request.salaryMin() != null && request.salaryMax() != null
                && request.salaryMin() > request.salaryMax()) {
            throw new IllegalArgumentException("Minimum salary cannot be greater than maximum salary");
        }
    }
}
