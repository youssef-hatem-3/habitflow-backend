package com.habitflow.backend.onboarding.controller;

import com.habitflow.backend.onboarding.OnboardingService;
import com.habitflow.backend.user.AuthenticatedUserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/onboarding")
public class OnboardingController {

    private final AuthenticatedUserService authenticatedUsers; // instance
    private final OnboardingService onboarding; // instance

    public OnboardingController(AuthenticatedUserService authenticatedUsers, OnboardingService onboarding) {
        this.authenticatedUsers = authenticatedUsers;
        this.onboarding = onboarding;
    } // constructor dependency injection
      // Spring brings the instances from Ioc container then inject it inside the constuctor

    @PutMapping("/completion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@AuthenticationPrincipal Jwt jwt) { // jwt.getSubject() to know the user who is trying to get into the system
        onboarding.complete(authenticatedUsers.resolveUserId(jwt.getSubject()));
    }
}
