package io.github.agilesoftware5.systemacademy.identity.interfaces.rest;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ActivateAccountCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.LoginCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.LogoutCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.RequestPasswordResetCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ResetPasswordCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.queryservices.UserQueryService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ActivateAccountCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RequestPasswordResetCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ResetPasswordCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.RevokedTokenRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.JwtAuthenticationFilter;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.JwtService;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.ActivateAccountResource;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.shared.infrastructure.config.SecurityConfig;
import io.github.agilesoftware5.systemacademy.shared.infrastructure.ratelimit.InMemoryRateLimiter;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.JsonAuthenticationEntryPoint;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.util.concurrent.Executor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CredentialController.class)
@EnableWebSecurity
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, JsonAuthenticationEntryPoint.class, InMemoryRateLimiter.class,
        CredentialControllerTest.Wiring.class})
@TestPropertySource(properties = {
        "app.jwt.secret=test-only-secret-with-at-least-32-characters",
        "app.jwt.expiration-minutes=60"
})
class CredentialControllerTest {

    @TestConfiguration
    static class Wiring {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }

        @Bean("credentialRequestsExecutor")
        Executor credentialRequestsExecutor() {
            return Runnable::run;
        }
    }

    @Autowired
    WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    Filter securityFilterChain;

    MockMvc mvc;

    @MockitoBean
    ActivateAccountCommandService activate;

    @MockitoBean
    RequestPasswordResetCommandService requestReset;

    @MockitoBean
    ResetPasswordCommandService reset;

    @MockitoBean
    UserQueryService userQueryService;

    @MockitoBean
    LoginCommandService loginCommandService;

    @MockitoBean
    LogoutCommandService logoutCommandService;

    @MockitoBean
    RevokedTokenRepository revokedTokenRepository;

    @MockitoBean
    UserRepository userRepository;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilterChain).build();
    }

    private static final String ACTIVATE = "/api/v1/auth/activate";
    private static final String FORGOT = "/api/v1/auth/forgot-password";
    private static final String RESET = "/api/v1/auth/reset-password";

    private org.springframework.test.web.servlet.ResultActions postJson(String url, String body, String forwardedFor) throws Exception {
        var request = post(url).contentType(MediaType.APPLICATION_JSON).content(body);
        if (forwardedFor != null) {
            request = request.header("X-Forwarded-For", forwardedFor);
        }
        return mvc.perform(request);
    }

    @Test
    void activatingIsPublicAndAnswersNoContent() throws Exception {
        when(activate.handle(any())).thenReturn(Result.success(null));

        postJson(ACTIVATE, "{\"token\":\"abc\",\"password\":\"una frase larga y segura\"}", "10.0.0.1").andExpect(status().isNoContent());

        verify(activate).handle(new ActivateAccountCommand("abc", "una frase larga y segura"));
    }

    @Test
    void anInvalidLinkIs400WithAGenericMessage() throws Exception {
        when(activate.handle(any())).thenReturn(Result.failure(ApplicationError.validationError("el enlace no es válido o ya venció")));

        postJson(ACTIVATE, "{\"token\":\"mal\",\"password\":\"una frase larga y segura\"}", "10.0.0.2")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("el enlace no es válido o ya venció"));
    }

    @Test
    void blankFieldsAreRejectedBeforeReachingTheService() throws Exception {
        postJson(ACTIVATE, "{\"token\":\"\",\"password\":\"\"}", "10.0.0.3").andExpect(status().isBadRequest());
        postJson(RESET, "{}", "10.0.0.3").andExpect(status().isBadRequest());

        verify(activate, never()).handle(any());
        verify(reset, never()).handle(any());
    }

    @Test
    void resettingIsPublicAndAnswersNoContent() throws Exception {
        when(reset.handle(any())).thenReturn(Result.success(null));

        postJson(RESET, "{\"token\":\"abc\",\"password\":\"otra frase larga y segura\"}", "10.0.0.4").andExpect(status().isNoContent());

        verify(reset).handle(new ResetPasswordCommand("abc", "otra frase larga y segura"));
    }

    @Test
    void forgotPasswordAlwaysAnswers202WithTheSameMessage() throws Exception {
        var known = postJson(FORGOT, "{\"email\":\"ana@colegio.edu\"}", "10.0.1.1").andExpect(status().isAccepted()).andReturn();
        var unknown = postJson(FORGOT, "{\"email\":\"nadie@colegio.edu\"}", "10.0.1.2").andExpect(status().isAccepted()).andReturn();
        var malformed = postJson(FORGOT, "{\"email\":\"no-es-correo\"}", "10.0.1.3").andExpect(status().isAccepted()).andReturn();

        assertThat(known.getResponse().getContentAsString()).isEqualTo(unknown.getResponse().getContentAsString())
                .isEqualTo(malformed.getResponse().getContentAsString());
        verify(requestReset, times(3)).handle(any(RequestPasswordResetCommand.class));
    }

    @Test
    void anInternalFailureWhileProcessingStillAnswers202() throws Exception {
        doThrow(new IllegalStateException("db caída")).when(requestReset).handle(any());

        postJson(FORGOT, "{\"email\":\"ana@colegio.edu\"}", "10.0.1.9").andExpect(status().isAccepted());
    }

    @Test
    void forgotPasswordIsLimitedPerClientAddress() throws Exception {
        for (int i = 0; i < 5; i++) {
            postJson(FORGOT, "{\"email\":\"a" + i + "@colegio.edu\"}", "10.0.2.1").andExpect(status().isAccepted());
        }

        postJson(FORGOT, "{\"email\":\"otra@colegio.edu\"}", "10.0.2.1").andExpect(status().isTooManyRequests());
        postJson(FORGOT, "{\"email\":\"otra@colegio.edu\"}", "10.0.2.2").andExpect(status().isAccepted());
    }

    @Test
    void aSpoofedFirstForwardedAddressDoesNotEvadeTheLimit() throws Exception {
        for (int i = 0; i < 5; i++) {
            postJson(FORGOT, "{\"email\":\"a@colegio.edu\"}", "1.1.1." + i + ", 10.0.3.1").andExpect(status().isAccepted());
        }

        postJson(FORGOT, "{\"email\":\"a@colegio.edu\"}", "9.9.9.9, 10.0.3.1").andExpect(status().isTooManyRequests());
    }

    @Test
    void activatingIsLimitedPerClientAddress() throws Exception {
        when(activate.handle(any())).thenReturn(Result.failure(ApplicationError.validationError("el enlace no es válido o ya venció")));
        for (int i = 0; i < 10; i++) {
            postJson(ACTIVATE, "{\"token\":\"t" + i + "\",\"password\":\"una frase larga y segura\"}", "10.0.4.1").andExpect(status().isBadRequest());
        }

        postJson(ACTIVATE, "{\"token\":\"t\",\"password\":\"una frase larga y segura\"}", "10.0.4.1").andExpect(status().isTooManyRequests());
    }

    @Test
    void resourcesNeverPrintThePasswordOrTheToken() {
        assertThat(new ActivateAccountResource("secreto-token", "mi contraseña").toString()).doesNotContain("secreto-token").doesNotContain("mi contraseña");
    }
}
