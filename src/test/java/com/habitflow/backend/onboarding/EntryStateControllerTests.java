package com.habitflow.backend.onboarding;

import com.habitflow.backend.HabitflowBackendApplication;
import com.habitflow.backend.config.SecurityConfig;
import com.habitflow.backend.onboarding.dto.EntryStateResponse;
import com.habitflow.backend.user.AuthenticatedUserService;
import com.habitflow.backend.user.controller.UserIdentityController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserIdentityController.class)
@ContextConfiguration(classes = HabitflowBackendApplication.class)
@ActiveProfiles("test")
@Import(SecurityConfig.class)
class EntryStateControllerTests {
    @Autowired MockMvc mvc;
    @MockitoBean AuthenticatedUserService authenticatedUsers;
    @MockitoBean EntryStateService entryState;

    @Test
    void requiresBearerAuthentication() throws Exception {
        mvc.perform(get("/api/v1/users/me/entry-state"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer")))
                .andExpect(header().exists("X-Correlation-Id"));
    }

    @Test
    void returnsStateForResolvedUser() throws Exception {
        UUID userId = UUID.randomUUID();
        when(authenticatedUsers.resolveUserId("auth0|user")).thenReturn(userId);
        when(entryState.get(userId)).thenReturn(new EntryStateResponse(true, false));
        mvc.perform(get("/api/v1/users/me/entry-state")
                        .with(jwt().jwt(token -> token.subject("auth0|user"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onboardingCompleted").value(true))
                .andExpect(jsonPath("$.hasCurrentMonthPlan").value(false));
    }
}
