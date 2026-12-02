package io.github.agilesoftware5.systemacademy.identity.interfaces.rest;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.LoginCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.LogoutCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.MfaCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.VerifyMfaLoginCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.queryservices.MfaQueryService;
import io.github.agilesoftware5.systemacademy.identity.application.queryservices.UserQueryService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.AuthenticatedSession;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.LoginOutcome;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.MfaSetup;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.SessionState;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.RevokedTokenRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.JwtAuthenticationFilter;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.JwtService;
import io.github.agilesoftware5.systemacademy.shared.application.ratelimit.RateLimiter;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.shared.infrastructure.config.SecurityConfig;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.JsonAuthenticationEntryPoint;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, MfaController.class})
@EnableWebSecurity
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, JsonAuthenticationEntryPoint.class})
@TestPropertySource(properties = {
        "app.jwt.secret=test-only-secret-with-at-least-32-characters",
        "app.jwt.expiration-minutes=60"
})
class MfaControllerSecurityTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    Filter securityFilterChain;

    @Autowired
    JwtService jwtService;

    MockMvc mvc;

    @MockitoBean
    MfaCommandService mfa;
    @MockitoBean
    VerifyMfaLoginCommandService verifyLogin;
    @MockitoBean
    MfaQueryService mfaQueryService;
    @MockitoBean
    LoginCommandService loginCommandService;
    @MockitoBean
    LogoutCommandService logoutCommandService;
    @MockitoBean
    UserQueryService userQueryService;
    @MockitoBean
    RateLimiter rateLimiter;
    @MockitoBean
    RevokedTokenRepository revokedTokenRepository;
    @MockitoBean
    UserRepository userRepository;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilterChain).build();
        when(userRepository.findSessionState(any())).thenReturn(Optional.of(new SessionState(true, null)));
        when(rateLimiter.tryAcquire(any(), org.mockito.ArgumentMatchers.anyInt(), any())).thenReturn(true);
    }

    private String session() {
        return "Bearer " + jwtService.generate(userId.toString(), Role.TEACHER.name());
    }

    private String challenge() {
        return "Bearer " + jwtService.generateMfaChallenge(userId.toString(), 5);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        var builder = request.contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            builder = builder.content(body);
        }
        if (token != null) {
            builder = builder.header("Authorization", token);
        }
        return mvc.perform(builder);
    }

    // ---- quién puede gestionar el segundo factor

    @Test
    void everyMfaManagementEndpointRequiresASession() throws Exception {
        send(get("/api/v1/auth/mfa/status"), null, null).andExpect(status().isUnauthorized());
        send(post("/api/v1/auth/mfa/setup"), null, null).andExpect(status().isUnauthorized());
        send(post("/api/v1/auth/mfa/enable"), null, "{\"code\":\"123456\"}").andExpect(status().isUnauthorized());
        send(post("/api/v1/auth/mfa/disable"), null, "{\"password\":\"x\",\"code\":\"123456\"}").andExpect(status().isUnauthorized());
        send(post("/api/v1/auth/mfa/recovery-codes"), null, "{\"password\":\"x\",\"code\":\"123456\"}").andExpect(status().isUnauthorized());
        verify(mfa, never()).setup(any());
    }

    @Test
    void aMfaChallengeTokenIsNeverAValidSession() throws Exception {
        send(get("/api/v1/auth/me"), challenge(), null).andExpect(status().isUnauthorized());
        send(get("/api/v1/auth/mfa/status"), challenge(), null).andExpect(status().isUnauthorized());
        send(post("/api/v1/auth/mfa/setup"), challenge(), null).andExpect(status().isUnauthorized());
        send(post("/api/v1/auth/mfa/disable"), challenge(), "{\"password\":\"x\",\"code\":\"123456\"}").andExpect(status().isUnauthorized());
        verify(mfa, never()).disable(any());
    }

    @Test
    void anExpiredSessionIsRejectedAgain() throws Exception {
        when(userRepository.findSessionState(any())).thenReturn(Optional.of(new SessionState(false, null)));

        send(get("/api/v1/auth/mfa/status"), session(), null).andExpect(status().isUnauthorized());
    }

    // ---- activar

    @Test
    void setupReturnsTheSecretAndIsNeverCached() throws Exception {
        when(mfa.setup(any())).thenReturn(Result.success(new MfaSetup("JBSWY3DPEHPK3PXP", "otpauth://totp/Criteria:ana%40x.pe?secret=JBSWY3DPEHPK3PXP")));

        send(post("/api/v1/auth/mfa/setup"), session(), null)
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.secret").value("JBSWY3DPEHPK3PXP"))
                .andExpect(jsonPath("$.otpauthUri").value(org.hamcrest.Matchers.startsWith("otpauth://totp/")));
    }

    @Test
    void enableReturnsTheRecoveryCodesOnceAndIsNeverCached() throws Exception {
        when(mfa.enable(any())).thenReturn(Result.success(List.of("ABCDE-FGHJK", "LMNPQ-RSTUV")));

        send(post("/api/v1/auth/mfa/enable"), session(), "{\"code\":\"123456\"}")
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.codes[0]").value("ABCDE-FGHJK"));
    }

    @Test
    void aWrongCodeIs422AndABlankOneIs400() throws Exception {
        when(mfa.enable(any())).thenReturn(Result.failure(ApplicationError.businessRuleViolation("el código no es correcto")));

        send(post("/api/v1/auth/mfa/enable"), session(), "{\"code\":\"000000\"}").andExpect(status().isUnprocessableContent());
        send(post("/api/v1/auth/mfa/enable"), session(), "{\"code\":\"\"}").andExpect(status().isBadRequest());
    }

    @Test
    void disablingAndRegeneratingRequireBothPasswordAndCode() throws Exception {
        send(post("/api/v1/auth/mfa/disable"), session(), "{\"password\":\"\",\"code\":\"123456\"}").andExpect(status().isBadRequest());
        send(post("/api/v1/auth/mfa/disable"), session(), "{\"password\":\"mi clave\"}").andExpect(status().isBadRequest());
        send(post("/api/v1/auth/mfa/recovery-codes"), session(), "{\"code\":\"123456\"}").andExpect(status().isBadRequest());
        verify(mfa, never()).disable(any());
        verify(mfa, never()).regenerateRecoveryCodes(any());
    }

    @Test
    void disablingAnswersNoContent() throws Exception {
        when(mfa.disable(any())).thenReturn(Result.success(null));

        send(post("/api/v1/auth/mfa/disable"), session(), "{\"password\":\"mi clave\",\"code\":\"123456\"}").andExpect(status().isNoContent());
    }

    @Test
    void theStatusShowsWhetherTheFactorIsOnAndHowManyCodesRemain() throws Exception {
        when(mfaQueryService.status(any())).thenReturn(new MfaQueryService.MfaStatus(true, 7));

        send(get("/api/v1/auth/mfa/status"), session(), null).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(true)).andExpect(jsonPath("$.recoveryCodesLeft").value(7));
    }

    // ---- iniciar sesión

    @Test
    void theLoginAnswersWithAChallengeWhenTheSecondFactorIsRequired() throws Exception {
        when(loginCommandService.handle(any())).thenReturn(Result.success(new LoginOutcome.MfaRequired("desafio-jwt")));

        send(post("/api/v1/auth/login"), null, "{\"email\":\"ana@x.pe\",\"password\":\"clave\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaRequired").value(true))
                .andExpect(jsonPath("$.challengeToken").value("desafio-jwt"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void theLoginKeepsTheOldShapeWhenThereIsNoSecondFactor() throws Exception {
        when(loginCommandService.handle(any())).thenReturn(Result.success(new LoginOutcome.Authenticated(new AuthenticatedSession("jwt", userId, Role.TEACHER))));

        send(post("/api/v1/auth/login"), null, "{\"email\":\"ana@x.pe\",\"password\":\"clave\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt"))
                .andExpect(jsonPath("$.mfaRequired").doesNotExist());
    }

    @Test
    void theSecondStepIsPublicAndReturnsTheSession() throws Exception {
        when(verifyLogin.handle(any())).thenReturn(Result.success(new AuthenticatedSession("jwt", userId, Role.TEACHER)));

        send(post("/api/v1/auth/login/mfa"), null, "{\"challengeToken\":\"desafio\",\"code\":\"123456\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt"));
    }

    @Test
    void aWrongSecondFactorIs422AndAnExpiredChallengeIs400() throws Exception {
        when(verifyLogin.handle(any())).thenReturn(Result.failure(ApplicationError.businessRuleViolation("el código no es correcto")));
        send(post("/api/v1/auth/login/mfa"), null, "{\"challengeToken\":\"desafio\",\"code\":\"000000\"}").andExpect(status().isUnprocessableContent());

        when(verifyLogin.handle(any())).thenReturn(Result.failure(ApplicationError.validationError("La verificación venció. Inicia sesión de nuevo.")));
        send(post("/api/v1/auth/login/mfa"), null, "{\"challengeToken\":\"viejo\",\"code\":\"000000\"}").andExpect(status().isBadRequest());
    }

    @Test
    void theSecondStepIsLimitedPerAddress() throws Exception {
        when(rateLimiter.tryAcquire(any(), org.mockito.ArgumentMatchers.anyInt(), any())).thenReturn(false);

        send(post("/api/v1/auth/login/mfa"), null, "{\"challengeToken\":\"desafio\",\"code\":\"123456\"}").andExpect(status().isTooManyRequests());
        verify(verifyLogin, never()).handle(any());
    }

    @Test
    void meReportsWhetherTheFactorIsActive() throws Exception {
        var user = io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User.register(new io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email("ana@x.pe"), "hash", "Ana", Role.TEACHER);
        when(userQueryService.handle(any(io.github.agilesoftware5.systemacademy.identity.domain.model.queries.GetCurrentUserQuery.class))).thenReturn(Optional.of(user));
        when(mfaQueryService.status(any())).thenReturn(new MfaQueryService.MfaStatus(true, 10));

        send(get("/api/v1/auth/me"), session(), null).andExpect(status().isOk()).andExpect(jsonPath("$.mfaEnabled").value(true));
    }
}
