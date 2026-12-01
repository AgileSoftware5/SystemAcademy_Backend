package io.github.agilesoftware5.systemacademy.institutions.application.commandservices;

import io.github.agilesoftware5.systemacademy.courses.domain.model.aggregates.Course;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.aggregates.Institution;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.MemberView;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;

import java.util.List;
import java.util.UUID;

public interface InstitutionCommandService {

    /** Alta de una institución y de su cuenta responsable (rol INSTITUTION). Queda PENDING hasta que el SUPERADMIN la valide. */
    record Registration(String institutionName, String kind, String address, String phone, String contactEmail,
                        String ownerFullName, String ownerEmail, String password) {
    }

    /** Alta de un docente o alumno dentro de la institución. studentCode solo aplica a alumnos (se genera si viene vacío). */
    record NewMember(String fullName, String email, String password, String role, String studentCode) {
    }

    record NewCourse(String name, String subject, UUID teacherId, String code, String description) {
    }

    Result<Institution> register(Registration registration);

    /** Solo el SUPERADMIN: valida la institución y registra su RUC. */
    Result<Institution> validate(UUID adminId, UUID institutionId, String ruc);

    Result<Institution> reject(UUID adminId, UUID institutionId, String reason);

    Result<MemberView> createMember(UUID ownerUserId, NewMember member);

    Result<Course> createCourse(UUID ownerUserId, NewCourse course);

    Result<Course> assignTeacher(UUID ownerUserId, UUID courseId, UUID teacherId);

    /** Matricula a los alumnos indicados; devuelve cuántos quedaron matriculados. */
    Result<Integer> enrollStudents(UUID ownerUserId, UUID courseId, List<UUID> studentIds);
}
