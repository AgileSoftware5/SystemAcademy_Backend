package io.github.agilesoftware5.systemacademy.institutions.application.queryservices;

import io.github.agilesoftware5.systemacademy.institutions.domain.model.aggregates.Institution;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.CourseStudentView;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionCourseView;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionStatus;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.MemberView;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InstitutionQueryService {

    /** Contacto del responsable, para que el SUPERADMIN sepa con quién coordinar la validación. */
    record OwnerContact(String fullName, String email) {
    }

    /** Estado de pago de la institución y su historial de intentos. */
    record PaymentSummary(Institution institution, List<io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.PaymentRecord> payments) {
    }

    Result<PaymentSummary> payment(UUID ownerUserId);

    /** La institución de este responsable, sea cual sea su estado. */
    Result<Institution> mine(UUID ownerUserId);

    List<Institution> list(InstitutionStatus statusOrNull);

    Optional<OwnerContact> ownerContact(UUID ownerUserId);

    /** Institución con todos sus docentes y alumnos, para que el SUPERADMIN la revise y, si hace falta, suspenda una cuenta. */
    record InstitutionDetail(Institution institution, List<MemberView> members) {
    }

    Result<InstitutionDetail> detail(UUID institutionId);

    Result<List<MemberView>> members(UUID ownerUserId, String roleOrNull);

    Result<List<InstitutionCourseView>> courses(UUID ownerUserId);

    Result<List<CourseStudentView>> courseStudents(UUID ownerUserId, UUID courseId);

    /** Alumno matriculado en el curso con ese código de alumno (para identificar exámenes en papel). */
    Optional<UUID> findEnrolledStudentByCode(UUID courseId, String studentCode);

    /** Código de alumno de cada usuario indicado (los que no lo tienen no aparecen). */
    java.util.Map<UUID, String> studentCodes(List<UUID> userIds);
}
