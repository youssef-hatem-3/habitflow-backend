package com.habitflow.backend.habit.repository;

import com.habitflow.backend.habit.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;
import java.time.LocalDate;

/** Named user-scoped reads only; inherited CRUD and reference operations remain unscoped.
 * Callers must authenticate and authorize writes in a service transaction.
 */
public interface HabitRepository extends JpaRepository<HabitEntity, String> {
    @Query("select e from HabitEntity e where e.plan.user.id = :userId order by e.id")
    List<HabitEntity> findAllByUserId(UUID userId);

    @Query("select e from HabitEntity e where e.plan.id = :planId and e.plan.user.id = :userId order by e.id")
    List<HabitEntity> findAllByPlanIdAndUserId(String planId, UUID userId);

    @Query("select e from HabitEntity e where e.id = :id and e.plan.user.id = :userId")
    Optional<HabitEntity> findByIdAndUserId(String id, UUID userId);

}
