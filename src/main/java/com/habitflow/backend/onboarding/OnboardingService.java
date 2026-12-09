package com.habitflow.backend.onboarding;

import com.habitflow.backend.common.ResourceNotFoundException;
import com.habitflow.backend.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class OnboardingService {

    private final UserRepository users;

    public OnboardingService(UserRepository users) {
        this.users = users;
    }

    @Transactional
    public void complete(UUID authenticatedUserId) {
        var user = users.findByAuthenticatedUserId(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.completeOnboarding();
    }
}
