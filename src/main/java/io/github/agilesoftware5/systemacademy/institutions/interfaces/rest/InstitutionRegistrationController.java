package io.github.agilesoftware5.systemacademy.institutions.interfaces.rest;

import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService;
import io.github.agilesoftware5.systemacademy.institutions.application.queryservices.InstitutionQueryService;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.RegisterInstitutionResource;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ApplicationErrorHttpMapper;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Registro público de una institución: crea a su responsable y la deja pendiente de validación. */
@RestController
@RequestMapping("/api/v1/auth/register-institution")
public class InstitutionRegistrationController {

    private final InstitutionCommandService commands;
    private final InstitutionQueryService queries;

    public InstitutionRegistrationController(InstitutionCommandService commands, InstitutionQueryService queries) {
        this.commands = commands;
        this.queries = queries;
    }

    @PostMapping
    @Operation(summary = "Registra una institución", description = "Público. La institución queda PENDING hasta que el SUPERADMIN la valide con su RUC.")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterInstitutionResource r) {
        var result = commands.register(new InstitutionCommandService.Registration(r.institutionName(), r.kind(), r.address(),
                r.phone(), r.contactEmail(), r.ownerFullName(), r.ownerEmail(), r.password()));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.status(201).body(InstitutionResourceAssembler.toResource(result.getValue(), queries));
    }
}
