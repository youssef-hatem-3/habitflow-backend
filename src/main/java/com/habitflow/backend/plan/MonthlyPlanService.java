package com.habitflow.backend.plan;

import com.habitflow.backend.common.ResourceConflictException;
import com.habitflow.backend.common.ResourceNotFoundException;
import com.habitflow.backend.plan.dto.MonthlyPlanDto;
import com.habitflow.backend.plan.entity.MonthlyPlanEntity;
import com.habitflow.backend.plan.repository.MonthlyPlanRepository;
import com.habitflow.backend.user.repository.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@ConditionalOnBean(MonthlyPlanRepository.class)
public class MonthlyPlanService {
    private static final String MONTH_CONSTRAINT = "monthly_plans_user_id_year_month_key";
    private final MonthlyPlanRepository plans;
    private final UserRepository users;

    public MonthlyPlanService(MonthlyPlanRepository plans, UserRepository users) {
        this.plans = plans;
        this.users = users;
    }

    public List<MonthlyPlanDto> list(UUID userId) {
        return plans.findAllByUserId(userId).stream().map(this::toDto).toList();
    }

    public boolean exists(String id) {
        return plans.existsById(id);
    }

    public MonthlyPlanDto save(UUID userId, String id, MonthlyPlanDto request) {
        if (!id.equals(request.id())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Path and body plan IDs must match");
        }
        var existing = plans.findById(id);
        if (existing.isPresent()) {
            var plan = existing.get();
            if (!plan.getUser().getId().equals(userId)) {
                throw new ResourceNotFoundException("Plan not found");
            }
            if (plan.getYear() != request.year() || plan.getMonth() != request.month()) {
                throw new ResourceConflictException("Plan year and month cannot change");
            }
            return toDto(plan);
        }
        var user = users.findByAuthenticatedUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        var plan = new MonthlyPlanEntity(id, request.year(), (short) request.month(), user);
        try {
            return toDto(plans.saveAndFlush(plan));
        } catch (DataIntegrityViolationException exception) {
            if (isMonthConflict(exception)) {
                throw new ResourceConflictException("Plan month already exists");
            }
            throw exception;
        }
    }

    private boolean isMonthConflict(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && MONTH_CONSTRAINT.equals(violation.getConstraintName())) {
                return true;
            }
        }
        return false;
    }

    private MonthlyPlanDto toDto(MonthlyPlanEntity plan) {
        return new MonthlyPlanDto(plan.getId(), plan.getYear(), plan.getMonth());
    }
}
