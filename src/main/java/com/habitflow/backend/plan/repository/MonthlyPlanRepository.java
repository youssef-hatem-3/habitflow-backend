package com.habitflow.backend.plan.repository;

import com.habitflow.backend.plan.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;
import java.time.LocalDate;

/** Named user-scoped reads only; inherited CRUD and reference operations remain unscoped.
 * Callers must authenticate and authorize writes in a service transaction.
 */
public interface MonthlyPlanRepository extends JpaRepository<MonthlyPlanEntity, String> {
    @Query("select e from MonthlyPlanEntity e where e.user.id = :userId order by e.year, e.month")
    List<MonthlyPlanEntity> findAllByUserId(UUID userId);

    @Query("select e from MonthlyPlanEntity e where e.user.id = :userId and e.year = :year and e.month = :month")
    Optional<MonthlyPlanEntity> findByUserIdAndYearAndMonth(UUID userId, Integer year, Short month);

    @Query("select e from MonthlyPlanEntity e where e.id = :id and e.user.id = :userId")
    Optional<MonthlyPlanEntity> findByIdAndUserId(String id, UUID userId);

}
