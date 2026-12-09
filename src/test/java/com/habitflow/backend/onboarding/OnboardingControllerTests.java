package com.habitflow.backend.onboarding;

import com.habitflow.backend.HabitflowBackendApplication;
import com.habitflow.backend.config.SecurityConfig;
import com.habitflow.backend.onboarding.controller.OnboardingController;
import com.habitflow.backend.user.AuthenticatedUserService;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OnboardingController.class)
@ContextConfiguration(classes = HabitflowBackendApplication.class)
@ActiveProfiles("test")
@Import(SecurityConfig.class)
class OnboardingControllerTests {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AuthenticatedUserService authenticatedUsers;

    @MockitoBean
    private OnboardingService onboarding;

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(put("/api/v1/onboarding/completion"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer")))
                .andExpect(header().exists("X-Correlation-Id"));
    }

    @Test
    void repeatedCompletionReturnsNoContentForAuthenticatedUser() throws Exception {
        UUID userId = UUID.randomUUID();
        when(authenticatedUsers.resolveUserId("auth0|first")).thenReturn(userId);

        for (int request = 0; request < 2; request++) {
            mvc.perform(put("/api/v1/onboarding/completion")
                            .with(jwt().jwt(token -> token.subject("auth0|first"))))
                    .andExpect(status().isNoContent());
        }

        verify(onboarding, times(2)).complete(userId);
    }

    @Test
    void routesEachValidatedSubjectToItsOwnUser() throws Exception {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        when(authenticatedUsers.resolveUserId("auth0|first")).thenReturn(first);
        when(authenticatedUsers.resolveUserId("auth0|second")).thenReturn(second);

        mvc.perform(put("/api/v1/onboarding/completion")
                        .with(jwt().jwt(token -> token.subject("auth0|first"))))
                .andExpect(status().isNoContent());
        mvc.perform(put("/api/v1/onboarding/completion")
                        .with(jwt().jwt(token -> token.subject("auth0|second"))))
                .andExpect(status().isNoContent());

        verify(onboarding).complete(first);
        verify(onboarding).complete(second);
    }
}
