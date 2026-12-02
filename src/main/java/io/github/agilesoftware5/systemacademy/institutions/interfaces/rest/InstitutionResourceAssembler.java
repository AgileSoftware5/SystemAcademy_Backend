package io.github.agilesoftware5.systemacademy.institutions.interfaces.rest;

import io.github.agilesoftware5.systemacademy.institutions.application.queryservices.InstitutionQueryService;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.aggregates.Institution;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.InstitutionResource;

final class InstitutionResourceAssembler {

    private InstitutionResourceAssembler() {
    }

    static InstitutionResource toResource(Institution i, InstitutionQueryService queries) {
        var owner = queries.ownerContact(i.getOwnerUserId()).orElse(null);
        return new InstitutionResource(i.getId(), i.getName(), i.getKind(), i.getAddress(), i.getPhone(), i.getContactEmail(),
                i.getStatus().name(), i.getRuc(), i.getRejectionReason(), i.getCreatedAt(), i.getValidatedAt(),
                owner == null ? null : owner.fullName(), owner == null ? null : owner.email(),
                i.getPaymentStatus().name(), i.getPaidAt());
    }
}
