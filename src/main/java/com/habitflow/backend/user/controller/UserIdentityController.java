package com.habitflow.backend.user.controller;

import com.habitflow.backend.user.AuthenticatedUserService;
import com.habitflow.backend.user.dto.UserIdentityResponse;
import com.habitflow.backend.onboarding.EntryStateService;
import com.habitflow.backend.onboarding.dto.EntryStateResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserIdentityController {

    private final AuthenticatedUserService authenticatedUsers;
    private final EntryStateService entryState;

    public UserIdentityController(AuthenticatedUserService authenticatedUsers, EntryStateService entryState) {
        this.authenticatedUsers = authenticatedUsers;
        this.entryState = entryState;
    }

    @GetMapping("/me")
    public UserIdentityResponse me(@AuthenticationPrincipal Jwt jwt) {
        return new UserIdentityResponse(authenticatedUsers.resolveUserId(jwt.getSubject()));
    }

    @GetMapping("/me/entry-state")
    public EntryStateResponse entryState(@AuthenticationPrincipal Jwt jwt) {
        return entryState.get(authenticatedUsers.resolveUserId(jwt.getSubject()));
    }
}
