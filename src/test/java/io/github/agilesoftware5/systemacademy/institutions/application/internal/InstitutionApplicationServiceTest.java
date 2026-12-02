package io.github.agilesoftware5.systemacademy.institutions.application.internal;

import io.github.agilesoftware5.systemacademy.courses.application.commandservices.CreateCourseCommandService;
import io.github.agilesoftware5.systemacademy.courses.application.commandservices.ManageCourseMembersCommandService;
import io.github.agilesoftware5.systemacademy.courses.domain.model.aggregates.Course;
import io.github.agilesoftware5.systemacademy.courses.domain.model.commands.CreateCourseCommand;
import io.github.agilesoftware5.systemacademy.courses.domain.model.valueobjects.Subject;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.RegisterUserCommandService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RegisterUserCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService.NewCourse;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService.NewMember;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService.Registration;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.aggregates.Institution;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionMember;
import io.github.agilesoftware5.systemacademy.institutions.domain.repositories.InstitutionRepository;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InstitutionApplicationServiceTest {

    private final InstitutionRepository institutions = mock(InstitutionRepository.class);
    private final RegisterUserCommandService registerUser = mock(RegisterUserCommandService.class);
    private final CreateCourseCommandService createCourse = mock(CreateCourseCommandService.class);
    private final ManageCourseMembersCommandService members = mock(ManageCourseMembersCommandService.class);
    private final org.springframework.context.ApplicationEventPublisher events = mock(org.springframework.context.ApplicationEventPublisher.class);
    private InstitutionApplicationService service;

    private final UUID ownerId = UUID.randomUUID();
    private Institution validated;

    @BeforeEach
    void setUp() {
        service = new InstitutionApplicationService(institutions, registerUser, createCourse, members, events);
        validated = Institution.register("Colegio San Martín", "COLEGIO", null, null, null, ownerId);
        validated.validate("20512345678", UUID.randomUUID(), Instant.now());
        when(institutions.findByOwner(ownerId)).thenReturn(Optional.of(validated));
    }

    private User user(Role role) {
        return User.register(new Email(UUID.randomUUID() + "@colegio.pe"), "hash", "Persona " + role, role);
    }

    private Registration registration(String password) {
        return new Registration("Colegio Nuevo", "COLEGIO", "Av. 1", "999", null, "Rosa Díaz", "rosa@colegio.pe", password);
    }

    // ---- registro

    @Test
    void registeringCreatesAnInstitutionOwnerAccountAndLeavesTheInstitutionPending() {
        var owner = user(Role.INSTITUTION);
        when(registerUser.handle(any())).thenReturn(Result.success(owner));
        when(institutions.save(any())).thenAnswer(i -> i.getArgument(0));

        var result = service.register(registration("clave-segura-1"));

        assertTrue(result.isSuccess());
        assertFalse(result.getValue().isValidated());
        assertEquals(owner.getId(), result.getValue().getOwnerUserId());
        var captor = ArgumentCaptor.forClass(RegisterUserCommand.class);
        verify(registerUser).handle(captor.capture());
        assertEquals(Role.INSTITUTION, captor.getValue().role());
    }

    @Test
    void registrationRejectsShortPasswordsWithoutCreatingAnything() {
        var result = service.register(registration("corta"));

        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, result.getError().code());
        verify(registerUser, never()).handle(any());
    }

    @Test
    void registrationFailsWhenTheEmailAlreadyExists() {
        when(registerUser.handle(any())).thenReturn(Result.failure(io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError.conflict("ya existe un usuario con ese email")));

        var result = service.register(registration("clave-segura-1"));

        assertEquals(ApplicationErrorCode.CONFLICT, result.getError().code());
        verify(institutions, never()).save(any());
    }

    // ---- validación por el SUPERADMIN

    @Test
    void theAdminValidatesWithARucAndTheInstitutionBecomesOperational() {
        var pending = Institution.register("Instituto Andino", "INSTITUTO", null, null, null, UUID.randomUUID());
        when(institutions.findById(pending.getId())).thenReturn(Optional.of(pending));
        when(institutions.save(any())).thenAnswer(i -> i.getArgument(0));

        var result = service.validate(UUID.randomUUID(), pending.getId(), "20600000001");

        assertTrue(result.isSuccess());
        assertTrue(result.getValue().isValidated());
        assertEquals("20600000001", result.getValue().getRuc());
    }

    @Test
    void validationFailsForABadRucAndForARucAlreadyInUse() {
        var pending = Institution.register("Instituto Andino", "INSTITUTO", null, null, null, UUID.randomUUID());
        when(institutions.findById(pending.getId())).thenReturn(Optional.of(pending));

        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, service.validate(UUID.randomUUID(), pending.getId(), "12").getError().code());

        when(institutions.existsByRuc("20600000001")).thenReturn(true);
        assertEquals(ApplicationErrorCode.CONFLICT, service.validate(UUID.randomUUID(), pending.getId(), "20600000001").getError().code());
        verify(institutions, never()).save(any());
    }

    @Test
    void validatingAnUnknownInstitutionIsNotFound() {
        when(institutions.findById(any())).thenReturn(Optional.empty());

        assertEquals(ApplicationErrorCode.NOT_FOUND, service.validate(UUID.randomUUID(), UUID.randomUUID(), "20600000001").getError().code());
    }

    // ---- puerta: solo una institución validada opera

    @Test
    void aPendingInstitutionCannotCreateUsersCoursesOrEnrollments() {
        var pendingOwner = UUID.randomUUID();
        when(institutions.findByOwner(pendingOwner)).thenReturn(Optional.of(
                Institution.register("Pendiente", "COLEGIO", null, null, null, pendingOwner)));

        var member = service.createMember(pendingOwner, new NewMember("Ana", "ana@x.pe", "clave-segura-1", "TEACHER", null));
        var course = service.createCourse(pendingOwner, new NewCourse("Filosofía 1", "Filosofía", UUID.randomUUID(), null, null));
        var list = service.members(pendingOwner, null);

        assertEquals(ApplicationErrorCode.FORBIDDEN, member.getError().code());
        assertEquals(ApplicationErrorCode.FORBIDDEN, course.getError().code());
        assertEquals(ApplicationErrorCode.FORBIDDEN, list.getError().code());
        verify(registerUser, never()).handle(any());
    }

    // ---- docentes y alumnos

    @Test
    void creatingAStudentGeneratesACodeWhenNoneIsGiven() {
        var student = user(Role.STUDENT);
        when(registerUser.handle(any())).thenReturn(Result.success(student));
        when(institutions.countStudents(validated.getId())).thenReturn(4);

        var result = service.createMember(ownerId, new NewMember("Luis", "luis@x.pe", "clave-segura-1", "student", null));

        assertTrue(result.isSuccess());
        assertEquals("A0005", result.getValue().studentCode());
        verify(institutions).addMember(student.getId(), validated.getId(), "A0005");
    }

    @Test
    void aGivenStudentCodeIsNormalizedAndMustBeUniqueInTheInstitution() {
        when(institutions.existsStudentCode(validated.getId(), "MAT-2026-01")).thenReturn(false, true);
        when(registerUser.handle(any())).thenReturn(Result.success(user(Role.STUDENT)));

        var first = service.createMember(ownerId, new NewMember("Luis", "l@x.pe", "clave-segura-1", "STUDENT", "mat-2026-01"));
        var second = service.createMember(ownerId, new NewMember("Eva", "e@x.pe", "clave-segura-1", "STUDENT", "MAT-2026-01"));

        assertEquals("MAT-2026-01", first.getValue().studentCode());
        assertEquals(ApplicationErrorCode.CONFLICT, second.getError().code());
    }

    @Test
    void creatingATeacherHasNoStudentCode() {
        var teacher = user(Role.TEACHER);
        when(registerUser.handle(any())).thenReturn(Result.success(teacher));

        var result = service.createMember(ownerId, new NewMember("Marta", "m@x.pe", "clave-segura-1", "TEACHER", "A1234"));

        assertNull(result.getValue().studentCode());
        verify(institutions).addMember(teacher.getId(), validated.getId(), null);
    }

    @Test
    void anInstitutionCannotCreateAdminsOrOtherInstitutions() {
        for (String role : new String[]{"ADMIN", "INSTITUTION", "ROOT", ""}) {
            var result = service.createMember(ownerId, new NewMember("X", "x@x.pe", "clave-segura-1", role, null));
            assertEquals(ApplicationErrorCode.VALIDATION_ERROR, result.getError().code(), role);
        }
        verify(registerUser, never()).handle(any());
    }

    // ---- cursos

    @Test
    void creatingACourseNeedsAnEnabledSubjectAndATeacherOfTheInstitution() {
        var teacherId = UUID.randomUUID();
        when(institutions.findMember(teacherId)).thenReturn(Optional.of(new InstitutionMember(teacherId, validated.getId(), null)));
        var created = Course.create(teacherId, ownerId, "C1", "Psicología", null, "ENR12345", validated.getId(), Subject.PSICOLOGIA);
        when(createCourse.handle(any())).thenReturn(Result.success(created));

        var ok = service.createCourse(ownerId, new NewCourse(null, "psicologia", teacherId, null, null));
        var badSubject = service.createCourse(ownerId, new NewCourse("Álgebra", "Matemática", teacherId, null, null));

        assertTrue(ok.isSuccess());
        var captor = ArgumentCaptor.forClass(CreateCourseCommand.class);
        verify(createCourse).handle(captor.capture());
        assertEquals(Subject.PSICOLOGIA, captor.getValue().subject());
        assertEquals(validated.getId(), captor.getValue().institutionId());
        assertEquals("Psicología", captor.getValue().name());
        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, badSubject.getError().code());
    }

    @Test
    void aTeacherOfAnotherInstitutionOrAStudentCannotBeAssigned() {
        var foreignTeacher = UUID.randomUUID();
        var student = UUID.randomUUID();
        when(institutions.findMember(foreignTeacher)).thenReturn(Optional.of(new InstitutionMember(foreignTeacher, UUID.randomUUID(), null)));
        when(institutions.findMember(student)).thenReturn(Optional.of(new InstitutionMember(student, validated.getId(), "A0001")));

        assertEquals(ApplicationErrorCode.VALIDATION_ERROR,
                service.createCourse(ownerId, new NewCourse("Filosofía", "Filosofía", foreignTeacher, null, null)).getError().code());
        assertEquals(ApplicationErrorCode.VALIDATION_ERROR,
                service.createCourse(ownerId, new NewCourse("Filosofía", "Filosofía", student, null, null)).getError().code());
        assertEquals(ApplicationErrorCode.VALIDATION_ERROR,
                service.createCourse(ownerId, new NewCourse("Filosofía", "Filosofía", null, null, null)).getError().code());
        verify(createCourse, never()).handle(any());
    }

    @Test
    void reassigningTheTeacherRequiresACourseOfTheInstitution() {
        var courseId = UUID.randomUUID();
        var teacherId = UUID.randomUUID();
        when(institutions.findMember(teacherId)).thenReturn(Optional.of(new InstitutionMember(teacherId, validated.getId(), null)));
        when(institutions.findCourseInstitution(courseId)).thenReturn(Optional.of(UUID.randomUUID()));

        var foreign = service.assignTeacher(ownerId, courseId, teacherId);

        assertEquals(ApplicationErrorCode.NOT_FOUND, foreign.getError().code());
        verify(members, never()).assignInstructor(any(), any());

        when(institutions.findCourseInstitution(courseId)).thenReturn(Optional.of(validated.getId()));
        when(members.assignInstructor(courseId, teacherId)).thenReturn(Result.success(
                Course.create(teacherId, ownerId, "C", "N", null, "E", validated.getId(), Subject.FILOSOFIA)));
        assertTrue(service.assignTeacher(ownerId, courseId, teacherId).isSuccess());
    }

    // ---- matrículas

    @Test
    void enrollingOnlyAcceptsStudentsOfTheInstitution() {
        var courseId = UUID.randomUUID();
        var mine = UUID.randomUUID();
        var foreign = UUID.randomUUID();
        when(institutions.findCourseInstitution(courseId)).thenReturn(Optional.of(validated.getId()));
        when(institutions.findMember(mine)).thenReturn(Optional.of(new InstitutionMember(mine, validated.getId(), "A0001")));
        when(institutions.findMember(foreign)).thenReturn(Optional.of(new InstitutionMember(foreign, UUID.randomUUID(), "B0001")));
        when(members.enrollStudent(any(), any())).thenReturn(Result.success(null));

        var rejected = service.enrollStudents(ownerId, courseId, List.of(mine, foreign));

        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, rejected.getError().code());
        verify(members, never()).enrollStudent(any(), any());

        var ok = service.enrollStudents(ownerId, courseId, List.of(mine));
        assertEquals(1, ok.getValue());
        verify(members).enrollStudent(courseId, mine);
    }

    @Test
    void enrollingATeacherAsAStudentIsRejected() {
        var courseId = UUID.randomUUID();
        var teacher = UUID.randomUUID();
        when(institutions.findCourseInstitution(courseId)).thenReturn(Optional.of(validated.getId()));
        when(institutions.findMember(teacher)).thenReturn(Optional.of(new InstitutionMember(teacher, validated.getId(), null)));

        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, service.enrollStudents(ownerId, courseId, List.of(teacher)).getError().code());
    }

    @Test
    void findingAStudentByCodeOnlyWorksForStudentsEnrolledInThatCourse() {
        var courseId = UUID.randomUUID();
        var studentId = UUID.randomUUID();
        when(institutions.findCourseInstitution(courseId)).thenReturn(Optional.of(validated.getId()));
        when(institutions.findStudentIdByCode(validated.getId(), "A0001")).thenReturn(Optional.of(studentId));
        when(institutions.listCourseStudents(courseId)).thenReturn(List.of());

        assertTrue(service.findEnrolledStudentByCode(courseId, "A0001").isEmpty());

        when(institutions.listCourseStudents(courseId)).thenReturn(List.of(
                new io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.CourseStudentView(studentId, "Luis", "l@x.pe", "A0001")));
        assertEquals(studentId, service.findEnrolledStudentByCode(courseId, "A0001").orElseThrow());
        assertTrue(service.findEnrolledStudentByCode(courseId, " ").isEmpty());
    }

    // ---- pago simulado

    @Test
    void payingWithATestCardMarksTheInstitutionPaidAndPublishesTheEvent() {
        var result = service.pay(ownerId, new InstitutionCommandService.PaymentRequest("CARD", "4242 4242 4242 4242"));

        assertTrue(result.isSuccess());
        assertTrue(validated.isPaid());
        assertTrue(result.getValue().reference().endsWith("****4242"));
        assertFalse(result.getValue().reference().contains("4242 4242"));
        verify(institutions).addPayment(any());
        verify(events).publishEvent(any(io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionPaidEvent.class));
    }

    @Test
    void theDeclinedTestCardLeavesTheInstitutionUnpaidAndKeepsAHistoryEntry() {
        var result = service.pay(ownerId, new InstitutionCommandService.PaymentRequest("CARD", "4000000000000002"));

        assertTrue(result.isFailure());
        assertEquals(io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode.PAYMENT_REQUIRED, result.getError().code());
        assertFalse(validated.isPaid());
        verify(institutions).addPayment(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void anInvalidCardNumberIsRejectedWithoutAnyRecord() {
        var result = service.pay(ownerId, new InstitutionCommandService.PaymentRequest("CARD", "1234"));

        assertEquals(io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode.VALIDATION_ERROR, result.getError().code());
        verify(institutions, never()).addPayment(any());
    }

    @Test
    void yapeAndTransferNeedNoCardData() {
        assertTrue(service.pay(ownerId, new InstitutionCommandService.PaymentRequest("YAPE", null)).isSuccess());
    }

    @Test
    void anUnknownMethodIsRejected() {
        var result = service.pay(ownerId, new InstitutionCommandService.PaymentRequest("BITCOIN", null));

        assertEquals(io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode.VALIDATION_ERROR, result.getError().code());
    }

    @Test
    void payingTwiceIsAConflict() {
        service.pay(ownerId, new InstitutionCommandService.PaymentRequest("YAPE", null));

        var second = service.pay(ownerId, new InstitutionCommandService.PaymentRequest("YAPE", null));

        assertEquals(io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode.CONFLICT, second.getError().code());
    }

    @Test
    void aPendingInstitutionCannotPay() {
        var pending = Institution.register("Colegio Nuevo", "COLEGIO", null, null, null, UUID.randomUUID());
        when(institutions.findByOwner(pending.getOwnerUserId())).thenReturn(Optional.of(pending));

        var result = service.pay(pending.getOwnerUserId(), new InstitutionCommandService.PaymentRequest("YAPE", null));

        assertEquals(io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode.BUSINESS_RULE_VIOLATION, result.getError().code());
    }

    @Test
    void theAdminCanEnableAValidatedInstitutionAsPaid() {
        when(institutions.findById(validated.getId())).thenReturn(Optional.of(validated));

        var result = service.enablePayment(UUID.randomUUID(), validated.getId());

        assertTrue(result.isSuccess());
        assertTrue(validated.isPaid());
        verify(events).publishEvent(any(io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionPaidEvent.class));
    }

    @Test
    void theAdminCannotEnableAnUnvalidatedOrAlreadyPaidInstitution() {
        var pending = Institution.register("Colegio Nuevo", "COLEGIO", null, null, null, UUID.randomUUID());
        when(institutions.findById(pending.getId())).thenReturn(Optional.of(pending));
        when(institutions.findById(validated.getId())).thenReturn(Optional.of(validated));
        validated.markPaid(Instant.now());

        assertEquals(io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode.BUSINESS_RULE_VIOLATION,
                service.enablePayment(UUID.randomUUID(), pending.getId()).getError().code());
        assertEquals(io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode.CONFLICT,
                service.enablePayment(UUID.randomUUID(), validated.getId()).getError().code());
    }
}
