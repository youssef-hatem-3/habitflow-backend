package com.habitflow.backend.user;

import com.habitflow.backend.user.entity.UserEntity;
import com.habitflow.backend.user.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

@Service
public class AuthenticatedUserService {

    private final UserRepository users;
    private final TransactionTemplate transaction;

    public AuthenticatedUserService(UserRepository users, PlatformTransactionManager transactionManager) {
        this.users = users;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public UUID resolveUserId(String validatedSubject) {
        if (validatedSubject == null || validatedSubject.isBlank()) {
            throw new IllegalArgumentException("Validated user subject is required");
        }
        var existing = users.findByAuthSubject(validatedSubject);
        if (existing.isPresent()) {
            return existing.get().getId();
        }
        try {
            return transaction.execute(status -> users.saveAndFlush(
                    new UserEntity(UUID.randomUUID(), validatedSubject)).getId());
        } catch (DataIntegrityViolationException conflict) {
            var winner = transaction.execute(status -> users.findByAuthSubject(validatedSubject));
            if (winner != null && winner.isPresent()) {
                return winner.get().getId();
            }
            throw conflict;
        }
    }
}
