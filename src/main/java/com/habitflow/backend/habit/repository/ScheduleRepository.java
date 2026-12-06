package com.habitflow.backend.habit.repository;

import com.habitflow.backend.habit.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;
import java.time.LocalDate;

/** Named user-scoped reads only; inherited CRUD and reference operations remain unscoped.
 * Callers must authenticate and authorize writes in a service transaction.
 */
public interface ScheduleRepository extends JpaRepository<ScheduleEntity, String> {
    @Query("select e from ScheduleEntity e where e.habit.id = :habitId and e.habit.plan.user.id = :userId")
    Optional<ScheduleEntity> findByHabitIdAndUserId(String habitId, UUID userId);

}
