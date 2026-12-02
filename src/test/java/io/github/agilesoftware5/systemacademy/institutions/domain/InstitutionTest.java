package io.github.agilesoftware5.systemacademy.institutions.domain;

import io.github.agilesoftware5.systemacademy.courses.domain.model.valueobjects.Subject;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.aggregates.Institution;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionStatus;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.Ruc;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InstitutionTest {

    private Institution pending() {
        return Institution.register("Colegio San Martín", "colegio", "Av. Lima 123", "999111222", "contacto@sanmartin.pe", UUID.randomUUID());
    }

    @Test
    void aNewInstitutionIsPendingAndHasNoRuc() {
        var institution = pending();

        assertEquals(InstitutionStatus.PENDING, institution.getStatus());
        assertFalse(institution.isValidated());
        assertNull(institution.getRuc());
        assertEquals("COLEGIO", institution.getKind());
    }

    @Test
    void validatingRegistersTheRucAndWhoDidIt() {
        var institution = pending();
        var admin = UUID.randomUUID();

        institution.validate("20512345678", admin, Instant.now());

        assertTrue(institution.isValidated());
        assertEquals("20512345678", institution.getRuc());
        assertEquals(admin, institution.getValidatedBy());
    }

    @Test
    void aMalformedRucIsRejectedAndTheInstitutionStaysPending() {
        var institution = pending();

        assertThrows(IllegalArgumentException.class, () -> institution.validate("123", UUID.randomUUID(), Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> institution.validate("2051234567A", UUID.randomUUID(), Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> institution.validate("99512345678", UUID.randomUUID(), Instant.now()));
        assertEquals(InstitutionStatus.PENDING, institution.getStatus());
    }

    @Test
    void aValidatedInstitutionCannotBeValidatedAgainNorRejected() {
        var institution = pending();
        institution.validate("10123456789", UUID.randomUUID(), Instant.now());

        assertThrows(IllegalStateException.class, () -> institution.validate("20512345678", UUID.randomUUID(), Instant.now()));
        assertThrows(IllegalStateException.class, () -> institution.reject("no", UUID.randomUUID(), Instant.now()));
    }

    @Test
    void aRejectedInstitutionKeepsTheReasonAndCanStillBeValidatedLater() {
        var institution = pending();
        institution.reject("no se pudo contactar", UUID.randomUUID(), Instant.now());

        assertEquals(InstitutionStatus.REJECTED, institution.getStatus());
        assertEquals("no se pudo contactar", institution.getRejectionReason());

        institution.validate("20512345678", UUID.randomUUID(), Instant.now());
        assertTrue(institution.isValidated());
        assertNull(institution.getRejectionReason());
    }

    @Test
    void registrationNeedsANameAndAKnownKind() {
        assertThrows(IllegalArgumentException.class, () -> Institution.register("  ", "COLEGIO", null, null, null, UUID.randomUUID()));
        assertThrows(IllegalArgumentException.class, () -> Institution.register("X", "PIRAMIDE", null, null, null, UUID.randomUUID()));
    }

    @Test
    void rucAcceptsTheValidPrefixesOnly() {
        for (String prefix : new String[]{"10", "15", "16", "17", "20"}) {
            assertEquals(prefix + "123456789", Ruc.parse(" " + prefix + "123456789 "));
        }
        assertThrows(IllegalArgumentException.class, () -> Ruc.parse(null));
        assertThrows(IllegalArgumentException.class, () -> Ruc.parse("30123456789"));
    }

    @Test
    void subjectsAreParsedFromNameOrLabelIgnoringCaseAndAccents() {
        assertEquals(Subject.HISTORIA_DEL_PERU, Subject.parse("Historia del Perú").orElseThrow());
        assertEquals(Subject.HISTORIA_DEL_PERU, Subject.parse("historia del peru").orElseThrow());
        assertEquals(Subject.HISTORIA_UNIVERSAL, Subject.parse("HISTORIA_UNIVERSAL").orElseThrow());
        assertEquals(Subject.FILOSOFIA, Subject.parse("Filosofia").orElseThrow());
        assertEquals(Subject.PSICOLOGIA, Subject.parse("Psicología").orElseThrow());
        assertTrue(Subject.parse("Matemática").isEmpty());
        assertTrue(Subject.parse(" ").isEmpty());
    }

    @Test
    void aNewInstitutionStartsUnpaid() {
        var institution = Institution.register("Colegio", "COLEGIO", null, null, null, java.util.UUID.randomUUID());

        org.junit.jupiter.api.Assertions.assertFalse(institution.isPaid());
        org.junit.jupiter.api.Assertions.assertEquals(
                io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.PaymentStatus.UNPAID, institution.getPaymentStatus());
    }

    @Test
    void onlyAValidatedInstitutionCanBeMarkedPaidAndOnlyOnce() {
        var institution = Institution.register("Colegio", "COLEGIO", null, null, null, java.util.UUID.randomUUID());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class, () -> institution.markPaid(java.time.Instant.now()));

        institution.validate("20512345678", java.util.UUID.randomUUID(), java.time.Instant.now());
        institution.markPaid(java.time.Instant.now());

        org.junit.jupiter.api.Assertions.assertTrue(institution.isPaid());
        org.junit.jupiter.api.Assertions.assertNotNull(institution.getPaidAt());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class, () -> institution.markPaid(java.time.Instant.now()));
    }
}
