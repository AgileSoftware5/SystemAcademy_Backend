package io.github.agilesoftware5.systemacademy.institutions.domain.repositories;

import io.github.agilesoftware5.systemacademy.institutions.domain.model.aggregates.Institution;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.CourseStudentView;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionCourseView;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionMember;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionStatus;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.MemberView;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InstitutionRepository {

    Institution save(Institution institution);

    Optional<Institution> findById(UUID id);

    Optional<Institution> findByOwner(UUID ownerUserId);

    List<Institution> findAll(InstitutionStatus statusOrNull);

    boolean existsByRuc(String ruc);

    void addMember(UUID userId, UUID institutionId, String studentCode);

    Optional<InstitutionMember> findMember(UUID userId);

    boolean existsStudentCode(UUID institutionId, String studentCode);

    int countStudents(UUID institutionId);

    Optional<UUID> findStudentIdByCode(UUID institutionId, String studentCode);

    List<MemberView> listMembers(UUID institutionId, String roleOrNull);

    List<InstitutionCourseView> listCourses(UUID institutionId);

    Optional<UUID> findCourseInstitution(UUID courseId);

    List<CourseStudentView> listCourseStudents(UUID courseId);

    Optional<String[]> findOwnerContact(UUID userId);

    java.util.Map<UUID, String> studentCodes(List<UUID> userIds);

    void addPayment(io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.PaymentRecord payment);

    List<io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.PaymentRecord> listPayments(UUID institutionId);
}
