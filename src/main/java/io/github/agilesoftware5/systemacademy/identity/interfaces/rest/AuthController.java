package io.github.agilesoftware5.systemacademy.identity.interfaces.rest;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.LoginCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.LogoutCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.queryservices.UserQueryService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.LogoutCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.queries.GetCurrentUserQuery;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.AuthenticatedToken;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.transform.CurrentUserResourceFromDomainAssembler;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.security.core.Authentication;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.AuthenticatedSessionResource;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.LoginResource;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.transform.AuthenticatedSessionResourceFromDomainAssembler;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.transform.LoginCommandFromResourceAssembler;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ApplicationErrorHttpMapper;
import jakarta.validation.Valid;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.VerifyMfaLoginCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.queryservices.MfaQueryService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.VerifyMfaLoginCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.LoginOutcome;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.MfaRequiredResource;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.VerifyMfaLoginResource;
import io.github.agilesoftware5.systemacademy.shared.application.ratelimit.RateLimiter;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ClientIp;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final LoginCommandService loginCommandService;
    private final UserQueryService userQueryService;
    private final LogoutCommandService logoutCommandService;
    private final VerifyMfaLoginCommandService verifyMfaLoginCommandService;
    private final MfaQueryService mfaQueryService;
    private final RateLimiter rateLimiter;

    public AuthController(
            LoginCommandService loginCommandService,
            UserQueryService userQueryService,
            LogoutCommandService logoutCommandService,
            VerifyMfaLoginCommandService verifyMfaLoginCommandService,
            MfaQueryService mfaQueryService,
            RateLimiter rateLimiter
    ) {
        this.verifyMfaLoginCommandService = verifyMfaLoginCommandService;
        this.mfaQueryService = mfaQueryService;
        this.rateLimiter = rateLimiter;
        this.loginCommandService = loginCommandService;
        this.userQueryService = userQueryService;
        this.logoutCommandService = logoutCommandService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginResource resource) {
        var result = loginCommandService.handle(LoginCommandFromResourceAssembler.toCommand(resource));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return switch (result.getValue()) {
            case LoginOutcome.Authenticated authenticated -> ResponseEntity.ok(AuthenticatedSessionResourceFromDomainAssembler.toResource(authenticated.session()));
            case LoginOutcome.MfaRequired required -> ResponseEntity.ok(new MfaRequiredResource(true, required.challengeToken()));
        };
    }

    @PostMapping("/login/mfa")
    public ResponseEntity<?> verifyMfa(@Valid @RequestBody VerifyMfaLoginResource resource, HttpServletRequest request) {
        if (!rateLimiter.tryAcquire("login-mfa:" + ClientIp.of(request), 20, java.time.Duration.ofMinutes(10))) {
            return ApplicationErrorHttpMapper.toResponse(ApplicationError.tooManyRequests("demasiados intentos, espera unos minutos"));
        }
        var result = verifyMfaLoginCommandService.handle(new VerifyMfaLoginCommand(resource.challengeToken(), resource.code()));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok(AuthenticatedSessionResourceFromDomainAssembler.toResource(result.getValue()));
    }

    @GetMapping("/me")
    @Operation(summary = "Datos del usuario autenticado", description = "Se obtiene a partir del subject del JWT.")
    @ApiResponse(responseCode = "200", description = "Usuario de la sesión actual")
    @ApiResponse(responseCode = "401", description = "Sin token, token inválido/expirado o cuenta ya no activa", content = @Content)
    public ResponseEntity<?> me(Authentication authentication) {
        var user = userQueryService.handle(new GetCurrentUserQuery(AuthenticatedUser.id(authentication)));
        if (user.isEmpty()) {
            return ApplicationErrorHttpMapper.toResponse(ApplicationError.unauthorized("la sesión no es válida"));
        }
        return ResponseEntity.ok(CurrentUserResourceFromDomainAssembler.toResource(user.get(), mfaQueryService.status(user.get().getId()).enabled()));
    }

    /** Invalida el token con el que se hace la petición; requiere estar autenticado. */
    @PostMapping("/logout")
    @Operation(summary = "Cerrar sesión", description = "Revoca el token actual (jti) hasta que expire.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido", content = @Content)
    public ResponseEntity<Void> logout(Authentication authentication) {
        var token = (AuthenticatedToken) authentication.getDetails();
        logoutCommandService.handle(new LogoutCommand(token.id(), token.expiresAt()));
        return ResponseEntity.noContent().build();
    }
}
