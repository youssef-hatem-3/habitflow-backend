package com.habitflow.backend.completion.repository;

import com.habitflow.backend.completion.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;
import java.time.LocalDate;

/** Named user-scoped reads only; inherited CRUD and reference operations remain unscoped.
 * Callers must authenticate and authorize writes in a service transaction.
 */
public interface DailyCompletionRepository extends JpaRepository<DailyCompletionEntity, DailyCompletionId> {
    @Query("select e from DailyCompletionEntity e where e.habit.plan.user.id = :userId and e.id.completionDate = :date order by e.id.habitId")
    List<DailyCompletionEntity> findAllByUserIdAndCompletionDate(UUID userId, LocalDate date);

    @Query("select e from DailyCompletionEntity e where e.id = :id and e.habit.plan.user.id = :userId")
    Optional<DailyCompletionEntity> findByIdAndUserId(DailyCompletionId id, UUID userId);

}
