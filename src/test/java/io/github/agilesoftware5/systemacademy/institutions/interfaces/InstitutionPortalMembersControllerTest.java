package io.github.agilesoftware5.systemacademy.institutions.interfaces;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.SessionState;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.RevokedTokenRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.JwtAuthenticationFilter;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.JwtService;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService.NewMember;
import io.github.agilesoftware5.systemacademy.institutions.application.queryservices.InstitutionQueryService;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.MemberView;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.InstitutionPortalController;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.shared.infrastructure.config.SecurityConfig;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.JsonAuthenticationEntryPoint;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InstitutionPortalController.class)
@EnableWebSecurity
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, JsonAuthenticationEntryPoint.class})
@TestPropertySource(properties = {
        "app.jwt.secret=test-only-secret-with-at-least-32-characters",
        "app.jwt.expiration-minutes=60"
})
class InstitutionPortalMembersControllerTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    Filter securityFilterChain;

    @Autowired
    JwtService jwtService;

    MockMvc mvc;

    @MockitoBean
    InstitutionCommandService commands;

    @MockitoBean
    InstitutionQueryService queries;

    @MockitoBean
    RevokedTokenRepository revokedTokenRepository;

    @MockitoBean
    UserRepository userRepository;

    private final UUID ownerId = UUID.randomUUID();
    private final UUID memberId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilterChain).build();
        when(userRepository.findSessionState(any())).thenReturn(Optional.of(new SessionState(true, null)));
    }

    private String bearer(String role) {
        return "Bearer " + jwtService.generate(ownerId.toString(), role);
    }

    private MemberView member(String status) {
        return new MemberView(memberId, "Luis Pérez", "luis@colegio.pe", "STUDENT", status, "A0001");
    }

    @Test
    void creatingAMemberNeedsNoPasswordAndReturnsThePendingAccount() throws Exception {
        when(commands.createMember(any(), any())).thenReturn(Result.success(member("PENDING_ACTIVATION")));

        mvc.perform(post("/api/v1/institution/users").header("Authorization", bearer("INSTITUTION")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Luis Pérez\",\"email\":\"luis@colegio.pe\",\"role\":\"STUDENT\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_ACTIVATION"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        var captor = ArgumentCaptor.forClass(NewMember.class);
        verify(commands).createMember(eq(ownerId), captor.capture());
        assertThat(captor.getValue().email()).isEqualTo("luis@colegio.pe");
    }

    @Test
    void resendingAnActivationReturnsTheMember() throws Exception {
        when(commands.resendMemberActivation(ownerId, memberId)).thenReturn(Result.success(member("PENDING_ACTIVATION")));

        mvc.perform(post("/api/v1/institution/users/" + memberId + "/resend-activation").header("Authorization", bearer("INSTITUTION")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(memberId.toString()));
    }

    @Test
    void anotherInstitutionsMemberIs404() throws Exception {
        when(commands.resendMemberActivation(any(), any())).thenReturn(Result.failure(ApplicationError.notFound("miembro no encontrado")));

        mvc.perform(post("/api/v1/institution/users/" + memberId + "/resend-activation").header("Authorization", bearer("INSTITUTION")))
                .andExpect(status().isNotFound());
    }

    @Test
    void suspendingAMemberReturnsTheUpdatedMember() throws Exception {
        when(commands.changeMemberStatus(ownerId, memberId, "SUSPENDED")).thenReturn(Result.success(member("SUSPENDED")));

        mvc.perform(patch("/api/v1/institution/users/" + memberId + "/status").header("Authorization", bearer("INSTITUTION"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUSPENDED"));
    }

    @Test
    void aBlankStatusIsRejectedBeforeTheService() throws Exception {
        mvc.perform(patch("/api/v1/institution/users/" + memberId + "/status").header("Authorization", bearer("INSTITUTION"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"\"}"))
                .andExpect(status().isBadRequest());

        verify(commands, never()).changeMemberStatus(any(), any(), any());
    }

    @Test
    void onlyTheInstitutionOwnerRoleCanManageMembers() throws Exception {
        for (String role : new String[]{"TEACHER", "STUDENT", "ADMIN"}) {
            mvc.perform(patch("/api/v1/institution/users/" + memberId + "/status").header("Authorization", bearer(role))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SUSPENDED\"}"))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/v1/institution/users/" + memberId + "/resend-activation").header("Authorization", bearer(role)))
                    .andExpect(status().isForbidden());
        }
        verify(commands, never()).changeMemberStatus(any(), any(), any());
        verify(commands, never()).resendMemberActivation(any(), any());
    }

    @Test
    void withoutATokenItIs401() throws Exception {
        mvc.perform(patch("/api/v1/institution/users/" + memberId + "/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isUnauthorized());
    }
}
