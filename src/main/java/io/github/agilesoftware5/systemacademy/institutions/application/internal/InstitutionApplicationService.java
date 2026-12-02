package io.github.agilesoftware5.systemacademy.institutions.application.internal;

import io.github.agilesoftware5.systemacademy.courses.application.commandservices.CreateCourseCommandService;
import io.github.agilesoftware5.systemacademy.courses.application.commandservices.ManageCourseMembersCommandService;
import io.github.agilesoftware5.systemacademy.courses.domain.model.aggregates.Course;
import io.github.agilesoftware5.systemacademy.courses.domain.model.commands.CreateCourseCommand;
import io.github.agilesoftware5.systemacademy.courses.domain.model.valueobjects.Subject;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ChangeUserStatusCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.InviteUserCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ResendActivationCommandService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ChangeUserStatusCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.InviteUserCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ResendActivationCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.UserStatus;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService;
import io.github.agilesoftware5.systemacademy.institutions.application.queryservices.InstitutionQueryService;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.aggregates.Institution;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.CourseStudentView;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionCourseView;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionStatus;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.MemberView;
import io.github.agilesoftware5.systemacademy.institutions.domain.repositories.InstitutionRepository;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.PaymentRecord;
import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionPaidEvent;
import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionRegisteredEvent;
import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionRejectedEvent;
import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionValidatedEvent;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class InstitutionApplicationService implements InstitutionCommandService, InstitutionQueryService {

    private static final Logger log = LoggerFactory.getLogger(InstitutionApplicationService.class);

    private final InstitutionRepository institutions;
    private final InviteUserCommandService inviteUser;
    private final ResendActivationCommandService resendActivation;
    private final ChangeUserStatusCommandService changeUserStatus;
    private final CreateCourseCommandService createCourse;
    private final ManageCourseMembersCommandService courseMembers;
    private final ApplicationEventPublisher events;

    public InstitutionApplicationService(InstitutionRepository institutions, InviteUserCommandService inviteUser,
                                         ResendActivationCommandService resendActivation, ChangeUserStatusCommandService changeUserStatus,
                                         CreateCourseCommandService createCourse, ManageCourseMembersCommandService courseMembers,
                                         ApplicationEventPublisher events) {
        this.institutions = institutions;
        this.inviteUser = inviteUser;
        this.resendActivation = resendActivation;
        this.changeUserStatus = changeUserStatus;
        this.createCourse = createCourse;
        this.courseMembers = courseMembers;
        this.events = events;
    }

    // ---- Alta y validación ----

    @Override
    @Transactional
    public Result<Institution> register(Registration r) {
        if (r.institutionName() == null || r.institutionName().isBlank()) {
            return Result.failure(ApplicationError.validationError("el nombre de la institución no puede estar vacío"));
        }
        var user = inviteUser.handle(new InviteUserCommand(r.ownerEmail(), r.ownerFullName(), Role.INSTITUTION, null));
        if (user.isFailure()) {
            return Result.failure(user.getError());
        }
        try {
            var institution = institutions.save(Institution.register(r.institutionName(), r.kind(), r.address(), r.phone(),
                    r.contactEmail(), user.getValue().getId()));
            events.publishEvent(new InstitutionRegisteredEvent(institution.getId(), institution.getName(), institution.getKind(),
                    user.getValue().getFullName(), user.getValue().getEmail().value()));
            log.info("institución registrada id={} estado={}", institution.getId(), institution.getStatus());
            return Result.success(institution);
        } catch (IllegalArgumentException ex) {
            // El usuario ya se creó dentro de la transacción: se revierte lanzando para que no quede una cuenta huérfana.
            throw new InvalidInstitutionDataException(ex.getMessage());
        }
    }

    @Override
    @Transactional
    public Result<Institution> validate(UUID adminId, UUID institutionId, String ruc) {
        var institution = institutions.findById(institutionId).orElse(null);
        if (institution == null) {
            return Result.failure(ApplicationError.notFound("institución no encontrada"));
        }
        try {
            institution.validate(ruc, adminId, Instant.now());
            if (institutions.existsByRuc(institution.getRuc())) {
                return Result.failure(ApplicationError.conflict("ya existe una institución validada con ese RUC"));
            }
            var saved = institutions.save(institution);
            institutions.findOwnerContact(saved.getOwnerUserId()).ifPresent(owner -> events.publishEvent(
                    new InstitutionValidatedEvent(saved.getId(), saved.getName(), owner[0], owner[1], saved.getValidatedAt())));
            log.info("institución validada id={} por admin={}", institutionId, adminId);
            return Result.success(saved);
        } catch (IllegalArgumentException ex) {
            return Result.failure(ApplicationError.validationError(ex.getMessage()));
        } catch (IllegalStateException ex) {
            return Result.failure(ApplicationError.conflict(ex.getMessage()));
        }
    }

    @Override
    @Transactional
    public Result<Institution> reject(UUID adminId, UUID institutionId, String reason) {
        var institution = institutions.findById(institutionId).orElse(null);
        if (institution == null) {
            return Result.failure(ApplicationError.notFound("institución no encontrada"));
        }
        try {
            institution.reject(reason, adminId, Instant.now());
            var saved = institutions.save(institution);
            institutions.findOwnerContact(saved.getOwnerUserId()).ifPresent(owner -> events.publishEvent(
                    new InstitutionRejectedEvent(saved.getId(), saved.getName(), owner[0], owner[1], saved.getRejectionReason(), saved.getValidatedAt())));
            return Result.success(saved);
        } catch (IllegalStateException ex) {
            return Result.failure(ApplicationError.conflict(ex.getMessage()));
        }
    }

    // ---- Pago (simulado) ----

    private static final java.util.Set<String> PAYMENT_METHODS = java.util.Set.of("CARD", "YAPE", "TRANSFER");

    @Override
    @Transactional
    public Result<PaymentRecord> pay(UUID ownerUserId, PaymentRequest request) {
        var institution = institutions.findByOwner(ownerUserId).orElse(null);
        if (institution == null) {
            return Result.failure(ApplicationError.notFound("no tienes una institución registrada"));
        }
        if (!institution.isValidated()) {
            return Result.failure(ApplicationError.businessRuleViolation("solo una institución validada puede pagar el servicio"));
        }
        if (institution.isPaid()) {
            return Result.failure(ApplicationError.conflict("la institución ya tiene el servicio pagado"));
        }
        String method = request == null || request.method() == null ? "" : request.method().trim().toUpperCase();
        if (!PAYMENT_METHODS.contains(method)) {
            return Result.failure(ApplicationError.validationError("el método de pago debe ser CARD, YAPE o TRANSFER"));
        }
        String reference = "SIM-" + UUID.randomUUID().toString().substring(0, 8);
        boolean declined = false;
        if (method.equals("CARD")) {
            String digits = request.cardNumber() == null ? "" : request.cardNumber().replaceAll("[\\s-]", "");
            if (!digits.matches("\\d{13,19}") || !luhnValid(digits)) {
                return Result.failure(ApplicationError.validationError("el número de tarjeta no es válido (usa una tarjeta de prueba)"));
            }
            reference += "-****" + digits.substring(digits.length() - 4);
            declined = digits.endsWith("0002");   // tarjeta de prueba que el simulador rechaza
        }
        var now = Instant.now();
        if (declined) {
            institutions.addPayment(PaymentRecord.of(institution.getId(), method, PaymentRecord.DECLINED, reference, ownerUserId, now));
            log.info("pago simulado rechazado institución={}", institution.getId());
            return Result.failure(ApplicationError.paymentRequired("el pago fue rechazado por el simulador; prueba con otra tarjeta"));
        }
        institution.markPaid(now);
        institutions.save(institution);
        var record = PaymentRecord.of(institution.getId(), method, PaymentRecord.APPROVED, reference, ownerUserId, now);
        institutions.addPayment(record);
        events.publishEvent(new InstitutionPaidEvent(institution.getId()));
        log.info("pago simulado aprobado institución={} método={}", institution.getId(), method);
        return Result.success(record);
    }

    @Override
    @Transactional
    public Result<Institution> enablePayment(UUID adminId, UUID institutionId) {
        var institution = institutions.findById(institutionId).orElse(null);
        if (institution == null) {
            return Result.failure(ApplicationError.notFound("institución no encontrada"));
        }
        if (!institution.isValidated()) {
            return Result.failure(ApplicationError.businessRuleViolation("primero valida la institución; solo una validada puede pasar a PAGADO"));
        }
        if (institution.isPaid()) {
            return Result.failure(ApplicationError.conflict("la institución ya tiene el servicio pagado"));
        }
        var now = Instant.now();
        institution.markPaid(now);
        institutions.save(institution);
        institutions.addPayment(PaymentRecord.of(institution.getId(), "ADMIN", PaymentRecord.ENABLED_BY_ADMIN, "ADMIN-" + adminId.toString().substring(0, 8), adminId, now));
        events.publishEvent(new InstitutionPaidEvent(institution.getId()));
        log.info("institución habilitada como PAGADA por admin={} institución={}", adminId, institutionId);
        return Result.success(institution);
    }

    @Override
    public Result<PaymentSummary> payment(UUID ownerUserId) {
        var institution = institutions.findByOwner(ownerUserId).orElse(null);
        if (institution == null) {
            return Result.failure(ApplicationError.notFound("no tienes una institución registrada"));
        }
        return Result.success(new PaymentSummary(institution, institutions.listPayments(institution.getId())));
    }

    private static boolean luhnValid(String digits) {
        int sum = 0;
        boolean alt = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (alt) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            alt = !alt;
        }
        return sum % 10 == 0;
    }

    // ---- Gestión por el responsable de la institución ----

    @Override
    @Transactional
    public Result<MemberView> createMember(UUID ownerUserId, NewMember m) {
        var gate = requireValidated(ownerUserId);
        if (gate.isFailure()) {
            return Result.failure(gate.getError());
        }
        var institution = gate.getValue();
        Role role;
        try {
            role = Role.valueOf(m.role() == null ? "" : m.role().trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return Result.failure(ApplicationError.validationError("role debe ser TEACHER o STUDENT"));
        }
        if (role != Role.TEACHER && role != Role.STUDENT) {
            return Result.failure(ApplicationError.validationError("role debe ser TEACHER o STUDENT"));
        }
        String code = null;
        if (role == Role.STUDENT) {
            var resolved = resolveStudentCode(institution.getId(), m.studentCode());
            if (resolved.isFailure()) {
                return Result.failure(resolved.getError());
            }
            code = resolved.getValue();
        }
        var user = inviteUser.handle(new InviteUserCommand(m.email(), m.fullName(), role, institution.getName()));
        if (user.isFailure()) {
            return Result.failure(user.getError());
        }
        var created = user.getValue();
        institutions.addMember(created.getId(), institution.getId(), code);
        log.info("miembro creado institución={} rol={} userId={}", institution.getId(), role, created.getId());
        return Result.success(new MemberView(created.getId(), created.getFullName(), created.getEmail().value(),
                role.name(), created.getStatus().name(), code));
    }

    @Override
    @Transactional
    public Result<MemberView> resendMemberActivation(UUID ownerUserId, UUID memberUserId) {
        var gate = requireMember(ownerUserId, memberUserId);
        if (gate.isFailure()) {
            return Result.failure(gate.getError());
        }
        var institution = gate.getValue();
        var result = resendActivation.handle(new ResendActivationCommand(memberUserId, institution.getName()));
        return result.isFailure() ? Result.failure(result.getError()) : Result.success(memberView(result.getValue()));
    }

    @Override
    @Transactional
    public Result<MemberView> changeMemberStatus(UUID ownerUserId, UUID memberUserId, String status) {
        var gate = requireMember(ownerUserId, memberUserId);
        if (gate.isFailure()) {
            return Result.failure(gate.getError());
        }
        UserStatus target;
        try {
            target = UserStatus.valueOf(status == null ? "" : status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return Result.failure(ApplicationError.validationError("status debe ser ACTIVE o SUSPENDED"));
        }
        var result = changeUserStatus.handle(new ChangeUserStatusCommand(ownerUserId, memberUserId, target));
        return result.isFailure() ? Result.failure(result.getError()) : Result.success(memberView(result.getValue()));
    }

    /** La institución solo puede actuar sobre sus propios miembros; para cualquier otro la respuesta es la misma que si no existiera. */
    private Result<Institution> requireMember(UUID ownerUserId, UUID memberUserId) {
        var gate = requireValidated(ownerUserId);
        if (gate.isFailure()) {
            return gate;
        }
        var member = institutions.findMember(memberUserId);
        if (member.isEmpty() || !member.get().institutionId().equals(gate.getValue().getId())) {
            return Result.failure(ApplicationError.notFound("miembro no encontrado"));
        }
        return gate;
    }

    private MemberView memberView(User user) {
        return new MemberView(user.getId(), user.getFullName(), user.getEmail().value(), user.getRole().name(), user.getStatus().name(),
                institutions.studentCodes(List.of(user.getId())).get(user.getId()));
    }

    private Result<String> resolveStudentCode(UUID institutionId, String requested) {
        if (requested != null && !requested.isBlank()) {
            String code = requested.trim().toUpperCase();
            if (!code.matches("[A-Z0-9-]{3,30}")) {
                return Result.failure(ApplicationError.validationError("el código de alumno debe tener entre 3 y 30 letras, números o guiones"));
            }
            if (institutions.existsStudentCode(institutionId, code)) {
                return Result.failure(ApplicationError.conflict("ya existe un alumno con ese código en tu institución"));
            }
            return Result.success(code);
        }
        int next = institutions.countStudents(institutionId) + 1;
        String code;
        do {
            code = String.format("A%04d", next++);
        } while (institutions.existsStudentCode(institutionId, code));
        return Result.success(code);
    }

    @Override
    @Transactional
    public Result<Course> createCourse(UUID ownerUserId, NewCourse c) {
        var gate = requireValidated(ownerUserId);
        if (gate.isFailure()) {
            return Result.failure(gate.getError());
        }
        var institution = gate.getValue();
        var subject = Subject.parse(c.subject());
        if (subject.isEmpty()) {
            return Result.failure(ApplicationError.validationError(
                    "la materia debe ser Historia del Perú, Historia Universal, Filosofía o Psicología"));
        }
        var teacher = requireTeacher(institution, c.teacherId());
        if (teacher.isFailure()) {
            return Result.failure(teacher.getError());
        }
        String name = c.name() == null || c.name().isBlank() ? subject.get().label() : c.name().trim();
        String code = c.code() == null || c.code().isBlank()
                ? "C" + Long.toString(System.currentTimeMillis(), 36).toUpperCase() + UUID.randomUUID().toString().substring(0, 3).toUpperCase()
                : c.code().trim();
        return createCourse.handle(new CreateCourseCommand(c.teacherId(), ownerUserId, code, name, c.description(),
                institution.getId(), subject.get()));
    }

    @Override
    public Result<Course> assignTeacher(UUID ownerUserId, UUID courseId, UUID teacherId) {
        var gate = requireValidated(ownerUserId);
        if (gate.isFailure()) {
            return Result.failure(gate.getError());
        }
        var owned = requireOwnCourse(gate.getValue(), courseId);
        if (owned.isFailure()) {
            return Result.failure(owned.getError());
        }
        var teacher = requireTeacher(gate.getValue(), teacherId);
        if (teacher.isFailure()) {
            return Result.failure(teacher.getError());
        }
        return courseMembers.assignInstructor(courseId, teacherId);
    }

    @Override
    @Transactional
    public Result<Integer> enrollStudents(UUID ownerUserId, UUID courseId, List<UUID> studentIds) {
        var gate = requireValidated(ownerUserId);
        if (gate.isFailure()) {
            return Result.failure(gate.getError());
        }
        var institution = gate.getValue();
        var owned = requireOwnCourse(institution, courseId);
        if (owned.isFailure()) {
            return Result.failure(owned.getError());
        }
        if (studentIds == null || studentIds.isEmpty()) {
            return Result.failure(ApplicationError.validationError("indica al menos un alumno"));
        }
        for (UUID studentId : studentIds) {
            var member = institutions.findMember(studentId);
            if (member.isEmpty() || !member.get().institutionId().equals(institution.getId()) || member.get().studentCode() == null) {
                return Result.failure(ApplicationError.validationError("el alumno " + studentId + " no pertenece a tu institución"));
            }
        }
        int enrolled = 0;
        for (UUID studentId : studentIds) {
            var result = courseMembers.enrollStudent(courseId, studentId);
            if (result.isFailure()) {
                throw new InvalidInstitutionDataException(result.getError().message());
            }
            enrolled++;
        }
        return Result.success(enrolled);
    }

    // ---- Consultas ----

    @Override
    public Result<Institution> mine(UUID ownerUserId) {
        return institutions.findByOwner(ownerUserId)
                .map(Result::success)
                .orElseGet(() -> Result.failure(ApplicationError.notFound("no tienes una institución registrada")));
    }

    @Override
    public List<Institution> list(InstitutionStatus status) {
        return institutions.findAll(status);
    }

    @Override
    public Optional<OwnerContact> ownerContact(UUID ownerUserId) {
        return institutions.findOwnerContact(ownerUserId).map(c -> new OwnerContact(c[0], c[1]));
    }

    @Override
    public Result<InstitutionDetail> detail(UUID institutionId) {
        return institutions.findById(institutionId)
                .map(institution -> Result.success(new InstitutionDetail(institution, institutions.listMembers(institution.getId(), null))))
                .orElseGet(() -> Result.failure(ApplicationError.notFound("institución no encontrada")));
    }

    @Override
    public Result<List<MemberView>> members(UUID ownerUserId, String role) {
        var gate = requireValidated(ownerUserId);
        if (gate.isFailure()) {
            return Result.failure(gate.getError());
        }
        return Result.success(institutions.listMembers(gate.getValue().getId(), role == null || role.isBlank() ? null : role.trim().toUpperCase()));
    }

    @Override
    public Result<List<InstitutionCourseView>> courses(UUID ownerUserId) {
        var gate = requireValidated(ownerUserId);
        if (gate.isFailure()) {
            return Result.failure(gate.getError());
        }
        return Result.success(institutions.listCourses(gate.getValue().getId()));
    }

    @Override
    public Result<List<CourseStudentView>> courseStudents(UUID ownerUserId, UUID courseId) {
        var gate = requireValidated(ownerUserId);
        if (gate.isFailure()) {
            return Result.failure(gate.getError());
        }
        var owned = requireOwnCourse(gate.getValue(), courseId);
        if (owned.isFailure()) {
            return Result.failure(owned.getError());
        }
        return Result.success(institutions.listCourseStudents(courseId));
    }

    @Override
    public Optional<UUID> findEnrolledStudentByCode(UUID courseId, String studentCode) {
        if (studentCode == null || studentCode.isBlank()) {
            return Optional.empty();
        }
        return institutions.findCourseInstitution(courseId)
                .flatMap(institutionId -> institutions.findStudentIdByCode(institutionId, studentCode))
                .filter(studentId -> institutions.listCourseStudents(courseId).stream().anyMatch(s -> s.studentId().equals(studentId)));
    }

    @Override
    public Map<UUID, String> studentCodes(List<UUID> userIds) {
        return institutions.studentCodes(userIds);
    }

    // ---- Reglas compartidas ----

    private Result<Institution> requireValidated(UUID ownerUserId) {
        var institution = institutions.findByOwner(ownerUserId).orElse(null);
        if (institution == null) {
            return Result.failure(ApplicationError.notFound("no tienes una institución registrada"));
        }
        if (!institution.isValidated()) {
            String message = institution.getStatus() == InstitutionStatus.REJECTED
                    ? "tu institución no fue validada"
                    : "tu institución aún está pendiente de validación";
            return Result.failure(ApplicationError.forbidden(message));
        }
        return Result.success(institution);
    }

    private Result<Void> requireTeacher(Institution institution, UUID teacherId) {
        var member = teacherId == null ? Optional.<io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionMember>empty()
                : institutions.findMember(teacherId);
        if (member.isEmpty() || !member.get().institutionId().equals(institution.getId()) || member.get().studentCode() != null) {
            return Result.failure(ApplicationError.validationError("el docente indicado no pertenece a tu institución"));
        }
        return Result.success(null);
    }

    private Result<Void> requireOwnCourse(Institution institution, UUID courseId) {
        var owner = institutions.findCourseInstitution(courseId);
        if (owner.isEmpty() || !owner.get().equals(institution.getId())) {
            return Result.failure(ApplicationError.notFound("curso no encontrado en tu institución"));
        }
        return Result.success(null);
    }
}
