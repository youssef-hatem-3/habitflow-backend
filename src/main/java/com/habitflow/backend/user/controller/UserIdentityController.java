package com.habitflow.backend.user.controller;

import com.habitflow.backend.user.AuthenticatedUserService;
import com.habitflow.backend.user.dto.UserIdentityResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserIdentityController {

    private final AuthenticatedUserService authenticatedUsers;

    public UserIdentityController(AuthenticatedUserService authenticatedUsers) {
        this.authenticatedUsers = authenticatedUsers;
    }

    @GetMapping("/me")
    public UserIdentityResponse me(@AuthenticationPrincipal Jwt jwt) {
        return new UserIdentityResponse(authenticatedUsers.resolveUserId(jwt.getSubject()));
    }
}
