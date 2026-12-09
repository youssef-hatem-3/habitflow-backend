package com.habitflow.backend.onboarding;

import com.habitflow.backend.plan.repository.MonthlyPlanRepository;
import com.habitflow.backend.user.entity.UserEntity;
import com.habitflow.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EntryStateServiceTests {
    @Test
    void usesUtcMonthAcrossBoundary() {
        var users = mock(UserRepository.class);
        var plans = mock(MonthlyPlanRepository.class);
        UUID userId = UUID.randomUUID();
        when(users.findByAuthenticatedUserId(userId)).thenReturn(Optional.of(new UserEntity(userId, "test|user")));
        var january = new EntryStateService(users, plans,
                Clock.fixed(Instant.parse("2026-01-31T23:59:59Z"), ZoneOffset.UTC));
        var february = new EntryStateService(users, plans,
                Clock.fixed(Instant.parse("2026-02-01T00:00:00Z"), ZoneOffset.UTC));
        when(plans.findByUserIdAndYearAndMonth(userId, 2026, (short) 1)).thenReturn(Optional.of(mock(com.habitflow.backend.plan.entity.MonthlyPlanEntity.class)));

        assertTrue(january.get(userId).hasCurrentMonthPlan());
        assertFalse(february.get(userId).hasCurrentMonthPlan());
        verify(plans).findByUserIdAndYearAndMonth(userId, 2026, (short) 2);
    }
}
