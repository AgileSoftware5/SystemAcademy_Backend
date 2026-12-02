package io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Contratos REST del módulo de instituciones. */
public final class InstitutionResources {

    private InstitutionResources() {
    }

    public record RegisterInstitutionResource(
            @NotBlank String institutionName, String kind, String address, String phone, String contactEmail,
            @NotBlank String ownerFullName, @Email @NotBlank String ownerEmail, String botToken) {

        @Override
        public String toString() {
            return "RegisterInstitutionResource[institutionName=" + institutionName + "]";
        }
    }

    public record InstitutionDetailResource(InstitutionResource institution, List<MemberResource> members, long teachers, long students) {
    }

    public record RegistrationAcceptedResource(String message) {
    }

    public record ChangeMemberStatusResource(@NotBlank String status) {
    }

    public record InstitutionResource(UUID id, String name, String kind, String address, String phone, String contactEmail,
                                      String status, String ruc, String rejectionReason, Instant createdAt, Instant validatedAt,
                                      String ownerFullName, String ownerEmail, String paymentStatus, Instant paidAt) {
    }

    public record PayResource(@NotBlank String method, String cardNumber) {
    }

    public record PaymentItemResource(UUID id, String method, java.math.BigDecimal amount, String currency, String status,
                                      String reference, Instant createdAt) {
    }

    public record PaymentSummaryResource(String paymentStatus, Instant paidAt, String planName, java.math.BigDecimal amount,
                                         String currency, boolean aiEnabled, boolean simulated, java.util.List<PaymentItemResource> payments) {
    }

    public record ValidateInstitutionResource(@NotBlank String ruc) {
    }

    public record RejectInstitutionResource(String reason) {
    }

    public record CreateMemberResource(@NotBlank String fullName, @Email @NotBlank String email,
                                       @NotBlank String role, String studentCode) {
    }

    public record MemberResource(UUID id, String fullName, String email, String role, String status, String studentCode) {
    }

    public record CreateInstitutionCourseResource(String name, @NotBlank String subject, @NotNull UUID teacherId, String code,
                                                  String description) {
    }

    public record AssignTeacherResource(@NotNull UUID teacherId) {
    }

    public record EnrollStudentsResource(@NotEmpty List<UUID> studentIds) {
    }

    public record InstitutionCourseResource(UUID id, String code, String name, String subject, String enrollmentCode,
                                            UUID teacherId, String teacherName, int studentCount) {
    }

    public record CourseStudentResource(UUID id, String fullName, String email, String studentCode) {
    }
}
