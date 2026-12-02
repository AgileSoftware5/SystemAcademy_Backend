package io.github.agilesoftware5.systemacademy.institutions.interfaces.rest;

import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService;
import io.github.agilesoftware5.systemacademy.institutions.application.queryservices.InstitutionQueryService;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionStatus;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.InstitutionDetailResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.MemberResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.RejectInstitutionResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.ValidateInstitutionResource;
import io.github.agilesoftware5.systemacademy.shared.application.audit.AuditEntry;
import io.github.agilesoftware5.systemacademy.shared.application.audit.AuditLog;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ApplicationErrorHttpMapper;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** El SUPERADMIN revisa las instituciones registradas y las valida (registrando su RUC) o las rechaza. */
@RestController
@RequestMapping("/api/v1/admin/institutions")
@PreAuthorize("hasRole('ADMIN')")
public class AdminInstitutionController {

    private final InstitutionCommandService commands;
    private final InstitutionQueryService queries;
    private final AuditLog auditLog;

    public AdminInstitutionController(InstitutionCommandService commands, InstitutionQueryService queries, AuditLog auditLog) {
        this.commands = commands;
        this.queries = queries;
        this.auditLog = auditLog;
    }

    @GetMapping
    @Operation(summary = "Lista las instituciones", description = "Solo ADMIN. Filtro opcional status: PENDING, VALIDATED o REJECTED.")
    public ResponseEntity<?> list(@RequestParam(required = false) String status) {
        InstitutionStatus filter = null;
        if (status != null && !status.isBlank()) {
            try {
                filter = InstitutionStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                return ApplicationErrorHttpMapper.toResponse(ApplicationError.validationError("status debe ser PENDING, VALIDATED o REJECTED"));
            }
        }
        return ResponseEntity.ok(queries.list(filter).stream().map(i -> InstitutionResourceAssembler.toResource(i, queries)).toList());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de una institución con sus docentes y alumnos", description = "Solo ADMIN. Sirve para revisar la institución y, como último recurso, suspender una cuenta.")
    public ResponseEntity<?> detail(@PathVariable UUID id) {
        var result = queries.detail(id);
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        var members = result.getValue().members();
        return ResponseEntity.ok(new InstitutionDetailResource(
                InstitutionResourceAssembler.toResource(result.getValue().institution(), queries),
                members.stream().map(m -> new MemberResource(m.userId(), m.fullName(), m.email(), m.role(), m.status(), m.studentCode())).toList(),
                members.stream().filter(m -> "TEACHER".equals(m.role())).count(),
                members.stream().filter(m -> "STUDENT".equals(m.role())).count()));
    }

    @PostMapping("/{id}/validate")
    @Operation(summary = "Valida una institución y registra su RUC", description = "Solo ADMIN, tras coordinar con la institución por un canal externo.")
    public ResponseEntity<?> validate(@PathVariable UUID id, @Valid @RequestBody ValidateInstitutionResource resource, Authentication authentication) {
        var adminId = AuthenticatedUser.id(authentication);
        var result = commands.validate(adminId, id, resource.ruc());
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        auditLog.record(new AuditEntry(adminId, "INSTITUTION_VALIDATED", "INSTITUTION", id, result.getValue().getRuc()));
        return ResponseEntity.ok(InstitutionResourceAssembler.toResource(result.getValue(), queries));
    }

    @PostMapping("/{id}/payment/enable")
    @Operation(summary = "Habilita una institución como PAGADA", description = "Solo ADMIN. Pasa una institución validada de NO PAGADO a PAGADO y reanuda la calificación en espera. 409 si ya estaba pagada.")
    public ResponseEntity<?> enablePayment(@PathVariable UUID id, Authentication authentication) {
        var adminId = AuthenticatedUser.id(authentication);
        var result = commands.enablePayment(adminId, id);
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        auditLog.record(new AuditEntry(adminId, "INSTITUTION_PAYMENT_ENABLED", "INSTITUTION", id, null));
        return ResponseEntity.ok(InstitutionResourceAssembler.toResource(result.getValue(), queries));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Rechaza una institución", description = "Solo ADMIN. No aplica a una institución ya validada.")
    public ResponseEntity<?> reject(@PathVariable UUID id, @RequestBody(required = false) RejectInstitutionResource resource, Authentication authentication) {
        var adminId = AuthenticatedUser.id(authentication);
        var result = commands.reject(adminId, id, resource == null ? null : resource.reason());
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        auditLog.record(new AuditEntry(adminId, "INSTITUTION_REJECTED", "INSTITUTION", id, null));
        return ResponseEntity.ok(InstitutionResourceAssembler.toResource(result.getValue(), queries));
    }
}
