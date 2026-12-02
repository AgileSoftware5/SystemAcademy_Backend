package io.github.agilesoftware5.systemacademy.identity.interfaces.rest;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ActivateAccountCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.RequestPasswordResetCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ResetPasswordCommandService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ActivateAccountCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RequestPasswordResetCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ResetPasswordCommand;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.ActivateAccountResource;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.ForgotPasswordResource;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.MessageResource;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.ResetPasswordResource;
import io.github.agilesoftware5.systemacademy.shared.application.ratelimit.RateLimiter;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ApplicationErrorHttpMapper;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ClientIp;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.concurrent.Executor;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Credenciales", description = "Activar la cuenta, recuperar y restablecer la contraseña. Público.")
public class CredentialController {

    private static final Logger log = LoggerFactory.getLogger(CredentialController.class);
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final int FORGOT_LIMIT = 5;
    private static final int TOKEN_LIMIT = 10;
    private static final String FORGOT_REPLY = "Si el correo está registrado, te enviamos un enlace para continuar.";

    private final ActivateAccountCommandService activate;
    private final RequestPasswordResetCommandService requestReset;
    private final ResetPasswordCommandService reset;
    private final RateLimiter rateLimiter;
    private final Executor executor;

    public CredentialController(ActivateAccountCommandService activate, RequestPasswordResetCommandService requestReset,
                                ResetPasswordCommandService reset, RateLimiter rateLimiter,
                                @Qualifier("credentialRequestsExecutor") Executor executor) {
        this.activate = activate;
        this.requestReset = requestReset;
        this.reset = reset;
        this.rateLimiter = rateLimiter;
        this.executor = executor;
    }

    @PostMapping("/activate")
    @Operation(summary = "Define la primera contraseña con el enlace recibido por correo")
    public ResponseEntity<?> activate(@Valid @RequestBody ActivateAccountResource resource, HttpServletRequest request) {
        if (!rateLimiter.tryAcquire("activate:" + ClientIp.of(request), TOKEN_LIMIT, WINDOW)) {
            return tooMany();
        }
        var result = activate.handle(new ActivateAccountCommand(resource.token(), resource.password()));
        return result.isFailure() ? ApplicationErrorHttpMapper.toResponse(result.getError()) : ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Pide un enlace para restablecer la contraseña",
            description = "Responde siempre igual, exista o no el correo, para no revelar quién está registrado.")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordResource resource, HttpServletRequest request) {
        if (!rateLimiter.tryAcquire("forgot:" + ClientIp.of(request), FORGOT_LIMIT, WINDOW)) {
            return tooMany();
        }
        var command = new RequestPasswordResetCommand(resource.email());
        executor.execute(() -> {
            try {
                requestReset.handle(command);
            } catch (RuntimeException ex) {
                log.error("no se pudo procesar la solicitud de recuperación", ex);
            }
        });
        return ResponseEntity.accepted().body(new MessageResource(FORGOT_REPLY));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Define una contraseña nueva con el enlace recibido por correo")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordResource resource, HttpServletRequest request) {
        if (!rateLimiter.tryAcquire("reset:" + ClientIp.of(request), TOKEN_LIMIT, WINDOW)) {
            return tooMany();
        }
        var result = reset.handle(new ResetPasswordCommand(resource.token(), resource.password()));
        return result.isFailure() ? ApplicationErrorHttpMapper.toResponse(result.getError()) : ResponseEntity.noContent().build();
    }

    private static ResponseEntity<?> tooMany() {
        return ApplicationErrorHttpMapper.toResponse(ApplicationError.tooManyRequests("demasiados intentos, espera unos minutos"));
    }
}
