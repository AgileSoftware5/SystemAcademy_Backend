package io.github.agilesoftware5.systemacademy.institutions.interfaces;

import io.github.agilesoftware5.systemacademy.identity.domain.repositories.RevokedTokenRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.JwtAuthenticationFilter;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.JwtService;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService.Registration;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.aggregates.Institution;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.InstitutionRegistrationController;
import io.github.agilesoftware5.systemacademy.shared.application.botcheck.BotCheck;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.shared.infrastructure.config.SecurityConfig;
import io.github.agilesoftware5.systemacademy.shared.infrastructure.ratelimit.InMemoryRateLimiter;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.JsonAuthenticationEntryPoint;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InstitutionRegistrationController.class)
@EnableWebSecurity
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, JsonAuthenticationEntryPoint.class, InMemoryRateLimiter.class,
        InstitutionRegistrationControllerTest.Wiring.class})
@TestPropertySource(properties = {
        "app.jwt.secret=test-only-secret-with-at-least-32-characters",
        "app.jwt.expiration-minutes=60"
})
class InstitutionRegistrationControllerTest {

    @TestConfiguration
    static class Wiring {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    private static final String URL = "/api/v1/auth/register-institution";
    private static final String EXPECTED = "Si los datos son correctos, te enviamos un correo para activar tu cuenta.";

    @Autowired
    WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    Filter securityFilterChain;

    MockMvc mvc;

    @MockitoBean
    InstitutionCommandService commands;

    @MockitoBean
    BotCheck botCheck;

    @MockitoBean
    RevokedTokenRepository revokedTokenRepository;

    @MockitoBean
    UserRepository userRepository;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilterChain).build();
        when(botCheck.passes(any(), any())).thenReturn(true);
    }

    private static String body(String ownerEmail, String botToken) {
        return "{\"institutionName\":\"Colegio Nuevo\",\"kind\":\"COLEGIO\",\"ownerFullName\":\"Rosa Díaz\",\"ownerEmail\":\"" + ownerEmail
                + "\",\"botToken\":" + (botToken == null ? "null" : "\"" + botToken + "\"") + "}";
    }

    private ResultActions register(String ownerEmail, String ip) throws Exception {
        return mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body(ownerEmail, "tok")).header("X-Forwarded-For", ip));
    }

    private static String unique() {
        return UUID.randomUUID() + "@colegio.pe";
    }

    private static Institution institution() {
        return Institution.register("Colegio Nuevo", "COLEGIO", null, null, null, UUID.randomUUID());
    }

    @Test
    void registeringIsPublicAndAnswers202WithoutRevealingAnythingAboutTheInstitution() throws Exception {
        when(commands.register(any())).thenReturn(Result.success(institution()));

        register(unique(), "10.1.0.1").andExpect(status().isAccepted()).andExpect(jsonPath("$.message").value(EXPECTED))
                .andExpect(jsonPath("$.id").doesNotExist()).andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void anExistingEmailGetsExactlyTheSameAnswerAsANewOne() throws Exception {
        when(commands.register(any())).thenReturn(Result.success(institution()));
        var created = register("nueva@colegio.pe", "10.1.1.1").andReturn().getResponse();
        when(commands.register(any())).thenReturn(Result.failure(ApplicationError.conflict("ya existe un usuario con ese email")));

        var duplicated = register("existente@colegio.pe", "10.1.1.2").andReturn().getResponse();

        assertThat(duplicated.getStatus()).isEqualTo(created.getStatus()).isEqualTo(202);
        assertThat(duplicated.getContentAsString()).isEqualTo(created.getContentAsString());
    }

    @Test
    void otherErrorsAreStillReported() throws Exception {
        when(commands.register(any())).thenReturn(Result.failure(ApplicationError.validationError("el nombre de la institución no puede estar vacío")));

        register(unique(), "10.1.2.1").andExpect(status().isBadRequest());
    }

    @Test
    void theRequestCarriesNoPasswordAndTheServiceReceivesNone() throws Exception {
        when(commands.register(any())).thenReturn(Result.success(institution()));

        String email = unique();
        register(email, "10.1.3.1").andExpect(status().isAccepted());

        var captor = ArgumentCaptor.forClass(Registration.class);
        verify(commands).register(captor.capture());
        assertThat(captor.getValue().ownerEmail()).isEqualTo(email);
        assertThat(Registration.class.getRecordComponents()).extracting(c -> c.getName()).doesNotContain("password");
    }

    @Test
    void aFailedBotCheckNeverReachesTheService() throws Exception {
        when(botCheck.passes(any(), any())).thenReturn(false);

        register(unique(), "10.1.4.1").andExpect(status().isBadRequest());

        verify(commands, never()).register(any());
    }

    @Test
    void theBotTokenAndTheClientAddressAreSentToTheCheck() throws Exception {
        when(commands.register(any())).thenReturn(Result.success(institution()));

        register(unique(), "9.9.9.9, 10.1.5.1").andExpect(status().isAccepted());

        verify(botCheck).passes(eq("tok"), eq("10.1.5.1"));
    }

    @Test
    void registrationsAreLimitedPerAddress() throws Exception {
        when(commands.register(any())).thenReturn(Result.success(institution()));
        for (int i = 0; i < 5; i++) {
            register("r" + i + "@colegio.pe", "10.1.6.1").andExpect(status().isAccepted());
        }

        register("otra@colegio.pe", "10.1.6.1").andExpect(status().isTooManyRequests());
        register("otra@colegio.pe", "10.1.6.2").andExpect(status().isAccepted());
    }

    @Test
    void oneEmailCannotBeUsedToFloodAVictimFromManyAddresses() throws Exception {
        when(commands.register(any())).thenReturn(Result.success(institution()));
        for (int i = 0; i < 3; i++) {
            register("victima@colegio.pe", "10.1.7." + i).andExpect(status().isAccepted());
        }

        register("Victima@Colegio.pe", "10.1.7.9").andExpect(status().isTooManyRequests());
    }

    @Test
    void aMalformedEmailIsRejectedByValidation() throws Exception {
        register("no-es-correo", "10.1.8.1").andExpect(status().isBadRequest());

        verify(commands, never()).register(any());
    }
}
