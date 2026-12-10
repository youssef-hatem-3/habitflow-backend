package com.habitflow.backend.user.repository;

import com.habitflow.backend.user.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;
import java.time.LocalDate;

/** Named user-scoped reads only; inherited CRUD and reference operations remain unscoped.
 * Callers must authenticate and authorize writes in a service transaction.
 */
public interface UserRepository extends JpaRepository<UserEntity, UUID> {
    // Java Persistence Query Language
    @Query("select e from UserEntity e where e.id = :userId")
    Optional<UserEntity> findByAuthenticatedUserId(UUID userId);
    // Java Persistence Query Language  //  e = FullEntity // :authSubject = dynamic parameter
    @Query("select e from UserEntity e where e.authSubject = :authSubject")
    Optional<UserEntity> findByAuthSubject(String authSubject);
}
