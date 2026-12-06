package com.habitflow.backend.habit.repository;

import com.habitflow.backend.habit.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;
import java.time.LocalDate;

/** Named user-scoped reads only; inherited CRUD and reference operations remain unscoped.
 * Callers must authenticate and authorize writes in a service transaction.
 */
public interface HabitDefinitionVersionRepository extends JpaRepository<HabitDefinitionVersionEntity, String> {
    @Query("select e from HabitDefinitionVersionEntity e where e.habit.id = :habitId and e.habit.plan.user.id = :userId order by e.effectiveFrom, e.id")
    List<HabitDefinitionVersionEntity> findAllByHabitIdAndUserId(String habitId, UUID userId);

    @Query("select e from HabitDefinitionVersionEntity e, ScheduleEntity s where s.habit = e.habit and e.habit.id = :habitId and e.habit.plan.user.id = :userId and :date between s.startDate and s.endDate and :date between e.effectiveFrom and coalesce(e.effectiveTo, s.endDate) order by e.effectiveFrom, e.id")
    List<HabitDefinitionVersionEntity> findApplicableByHabitIdAndUserId(String habitId, UUID userId, LocalDate date);

}
