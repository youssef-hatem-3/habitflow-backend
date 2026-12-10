package com.habitflow.backend.plan.controller;

import com.habitflow.backend.plan.MonthlyPlanService;
import com.habitflow.backend.plan.dto.MonthlyPlanDto;
import com.habitflow.backend.user.AuthenticatedUserService;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@ConditionalOnBean(MonthlyPlanService.class)
@RequestMapping("/api/v1/plans")
public class MonthlyPlanController {
    private final AuthenticatedUserService authenticatedUsers;
    private final MonthlyPlanService plans;

    public MonthlyPlanController(AuthenticatedUserService authenticatedUsers, MonthlyPlanService plans) {
        this.authenticatedUsers = authenticatedUsers;
        this.plans = plans;
    }

    @GetMapping
    public List<MonthlyPlanDto> list(@AuthenticationPrincipal Jwt jwt) {
        return plans.list(authenticatedUsers.resolveUserId(jwt.getSubject()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MonthlyPlanDto> save(@AuthenticationPrincipal Jwt jwt,
            @PathVariable String id, @Valid @RequestBody MonthlyPlanDto request) {
        var userId = authenticatedUsers.resolveUserId(jwt.getSubject());
        boolean existed = plans.exists(id);
        var result = plans.save(userId, id, request);
        return existed ? ResponseEntity.ok(result) : ResponseEntity.status(201).body(result);
    }
}
