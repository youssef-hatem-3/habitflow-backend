package com.habitflow.backend.onboarding;

import com.habitflow.backend.common.ResourceNotFoundException;
import com.habitflow.backend.onboarding.dto.EntryStateResponse;
import com.habitflow.backend.plan.repository.MonthlyPlanRepository;
import com.habitflow.backend.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.YearMonth;
import java.util.UUID;

@Service
public class EntryStateService {
    private final UserRepository users;
    private final MonthlyPlanRepository plans;
    private final Clock clock;

    public EntryStateService(UserRepository users, MonthlyPlanRepository plans, Clock clock) {
        this.users = users;
        this.plans = plans;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public EntryStateResponse get(UUID authenticatedUserId) {
        var user = users.findByAuthenticatedUserId(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        var month = YearMonth.now(clock);
        boolean hasPlan = plans.findByUserIdAndYearAndMonth(authenticatedUserId,
                month.getYear(), (short) month.getMonthValue()).isPresent();
        return new EntryStateResponse(user.isOnboardingCompleted(), hasPlan);
    }
}
