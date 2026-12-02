package io.github.agilesoftware5.systemacademy.identity.interfaces.rest;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.MfaCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.queryservices.MfaQueryService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.DisableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.EnableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RegenerateRecoveryCodesCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.SetupMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.MfaCodeResource;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.MfaPasswordCodeResource;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.MfaSetupResource;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.MfaStatusResource;
import io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources.RecoveryCodesResource;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ApplicationErrorHttpMapper;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Verificación en dos pasos con app autenticadora (TOTP). Solo para quien ya inició sesión. */
@RestController
@RequestMapping("/api/v1/auth/mfa")
@Tag(name = "Verificación en dos pasos", description = "Activar, desactivar y recuperar el segundo factor. Requiere sesión.")
public class MfaController {

    private final MfaCommandService commands;
    private final MfaQueryService queries;

    public MfaController(MfaCommandService commands, MfaQueryService queries) {
        this.commands = commands;
        this.queries = queries;
    }

    @GetMapping("/status")
    @Operation(summary = "Estado del segundo factor de la cuenta")
    public ResponseEntity<?> status(Authentication authentication) {
        var status = queries.status(AuthenticatedUser.id(authentication));
        return ResponseEntity.ok(new MfaStatusResource(status.enabled(), status.recoveryCodesLeft()));
    }

    @PostMapping("/setup")
    @Operation(summary = "Genera el secreto y la URI del código QR", description = "El secreto se muestra una sola vez. No queda activo hasta confirmar un código en /enable.")
    public ResponseEntity<?> setup(Authentication authentication) {
        var result = commands.setup(new SetupMfaCommand(AuthenticatedUser.id(authentication)));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new MfaSetupResource(result.getValue().secret(), result.getValue().otpauthUri()));
    }

    @PostMapping("/enable")
    @Operation(summary = "Confirma el primer código y activa el segundo factor", description = "Devuelve los códigos de recuperación; no se vuelven a mostrar.")
    public ResponseEntity<?> enable(@Valid @RequestBody MfaCodeResource resource, Authentication authentication) {
        var result = commands.enable(new EnableMfaCommand(AuthenticatedUser.id(authentication), resource.code()));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new RecoveryCodesResource(result.getValue()));
    }

    @PostMapping("/disable")
    @Operation(summary = "Desactiva el segundo factor", description = "Exige la contraseña y un código vigente (de la app o de recuperación).")
    public ResponseEntity<?> disable(@Valid @RequestBody MfaPasswordCodeResource resource, Authentication authentication) {
        var result = commands.disable(new DisableMfaCommand(AuthenticatedUser.id(authentication), resource.password(), resource.code()));
        return result.isFailure() ? ApplicationErrorHttpMapper.toResponse(result.getError()) : ResponseEntity.noContent().build();
    }

    @PostMapping("/recovery-codes")
    @Operation(summary = "Genera códigos de recuperación nuevos", description = "Invalida los anteriores. Exige la contraseña y un código vigente.")
    public ResponseEntity<?> recoveryCodes(@Valid @RequestBody MfaPasswordCodeResource resource, Authentication authentication) {
        var result = commands.regenerateRecoveryCodes(new RegenerateRecoveryCodesCommand(AuthenticatedUser.id(authentication), resource.password(), resource.code()));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new RecoveryCodesResource(result.getValue()));
    }
}
