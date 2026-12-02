package io.github.agilesoftware5.systemacademy.institutions.interfaces.rest;

import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.RegisterInstitutionResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.RegistrationAcceptedResource;
import io.github.agilesoftware5.systemacademy.shared.application.botcheck.BotCheck;
import io.github.agilesoftware5.systemacademy.shared.application.ratelimit.RateLimiter;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ApplicationErrorHttpMapper;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ClientIp;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Locale;

/** Registro público de una institución: crea a su responsable sin contraseña y le envía el enlace para definirla. */
@RestController
@RequestMapping("/api/v1/auth/register-institution")
public class InstitutionRegistrationController {

    private static final Logger log = LoggerFactory.getLogger(InstitutionRegistrationController.class);
    private static final Duration WINDOW = Duration.ofHours(1);
    private static final int PER_IP = 5;
    private static final int PER_EMAIL = 3;
    private static final String ACCEPTED = "Si los datos son correctos, te enviamos un correo para activar tu cuenta.";

    private final InstitutionCommandService commands;
    private final RateLimiter rateLimiter;
    private final BotCheck botCheck;

    public InstitutionRegistrationController(InstitutionCommandService commands, RateLimiter rateLimiter, BotCheck botCheck) {
        this.commands = commands;
        this.rateLimiter = rateLimiter;
        this.botCheck = botCheck;
    }

    @PostMapping
    @Operation(summary = "Registra una institución",
            description = "Público. Responde igual exista o no el correo. La institución queda PENDING hasta que el SUPERADMIN la valide con su RUC.")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterInstitutionResource r, HttpServletRequest request) {
        String ip = ClientIp.of(request);
        if (!rateLimiter.tryAcquire("register-ip:" + ip, PER_IP, WINDOW)) {
            return tooMany();
        }
        if (!botCheck.passes(r.botToken(), ip)) {
            return ApplicationErrorHttpMapper.toResponse(ApplicationError.validationError("no se pudo verificar que eres una persona, intenta de nuevo"));
        }
        if (!rateLimiter.tryAcquire("register-email:" + r.ownerEmail().trim().toLowerCase(Locale.ROOT), PER_EMAIL, WINDOW)) {
            return tooMany();
        }
        var result = commands.register(new InstitutionCommandService.Registration(r.institutionName(), r.kind(), r.address(),
                r.phone(), r.contactEmail(), r.ownerFullName(), r.ownerEmail()));
        if (result.isFailure() && result.getError().code() != ApplicationErrorCode.CONFLICT) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        if (result.isFailure()) {
            log.info("registro de institución ignorado: el correo ya tiene cuenta");
        }
        return ResponseEntity.accepted().body(new RegistrationAcceptedResource(ACCEPTED));
    }

    private static ResponseEntity<?> tooMany() {
        return ApplicationErrorHttpMapper.toResponse(ApplicationError.tooManyRequests("demasiados intentos, espera unos minutos"));
    }
}
