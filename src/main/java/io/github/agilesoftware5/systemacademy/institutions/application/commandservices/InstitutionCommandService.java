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
                        String ownerFullName, String ownerEmail) {
    }

    /** Alta de un docente o alumno dentro de la institución. studentCode solo aplica a alumnos (se genera si viene vacío). */
    record NewMember(String fullName, String email, String role, String studentCode) {
    }

    record NewCourse(String name, String subject, UUID teacherId, String code, String description) {
    }

    /** Pago simulado: method es CARD, YAPE o TRANSFER; cardNumber solo aplica a CARD y nunca se guarda. */
    record PaymentRequest(String method, String cardNumber) {
    }

    Result<Institution> register(Registration registration);

    /** El responsable paga el servicio (simulado). Un pago aprobado habilita la IA de la institución. */
    Result<io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.PaymentRecord> pay(UUID ownerUserId, PaymentRequest request);

    /** Solo el SUPERADMIN: pasa una institución validada de NO PAGADO a PAGADO. */
    Result<Institution> enablePayment(UUID adminId, UUID institutionId);

    /** Solo el SUPERADMIN: valida la institución y registra su RUC. */
    Result<Institution> validate(UUID adminId, UUID institutionId, String ruc);

    Result<Institution> reject(UUID adminId, UUID institutionId, String reason);

    Result<MemberView> createMember(UUID ownerUserId, NewMember member);

    /** Reenvía el correo de activación a un miembro de la institución que aún no definió su contraseña. */
    Result<MemberView> resendMemberActivation(UUID ownerUserId, UUID memberUserId);

    /** Suspende o reactiva (status ACTIVE o SUSPENDED) a un docente o alumno de la propia institución. */
    Result<MemberView> changeMemberStatus(UUID ownerUserId, UUID memberUserId, String status);

    Result<Course> createCourse(UUID ownerUserId, NewCourse course);

    Result<Course> assignTeacher(UUID ownerUserId, UUID courseId, UUID teacherId);

    /** Matricula a los alumnos indicados; devuelve cuántos quedaron matriculados. */
    Result<Integer> enrollStudents(UUID ownerUserId, UUID courseId, List<UUID> studentIds);
}
