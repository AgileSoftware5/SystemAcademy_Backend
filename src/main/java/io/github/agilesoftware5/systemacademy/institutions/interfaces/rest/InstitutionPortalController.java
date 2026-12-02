package io.github.agilesoftware5.systemacademy.institutions.interfaces.rest;

import io.github.agilesoftware5.systemacademy.courses.domain.model.valueobjects.Subject;
import io.github.agilesoftware5.systemacademy.courses.interfaces.rest.transform.CourseResourceFromDomainAssembler;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.BillingPlan;
import io.github.agilesoftware5.systemacademy.institutions.application.queryservices.InstitutionQueryService;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.AssignTeacherResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.CourseStudentResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.CreateInstitutionCourseResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.ChangeMemberStatusResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.CreateMemberResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.EnrollStudentsResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.InstitutionCourseResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.MemberResource;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ApplicationErrorHttpMapper;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.AuthenticatedUser;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.PayResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.PaymentItemResource;
import io.github.agilesoftware5.systemacademy.institutions.interfaces.rest.resources.InstitutionResources.PaymentSummaryResource;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/** Panel del responsable de una institución validada: sus docentes, alumnos y cursos. */
@RestController
@RequestMapping("/api/v1/institution")
@PreAuthorize("hasRole('INSTITUTION')")
public class InstitutionPortalController {

    private final InstitutionCommandService commands;
    private final InstitutionQueryService queries;

    public InstitutionPortalController(InstitutionCommandService commands, InstitutionQueryService queries) {
        this.commands = commands;
        this.queries = queries;
    }

    @GetMapping("/me")
    @Operation(summary = "Datos y estado de mi institución")
    public ResponseEntity<?> me(Authentication authentication) {
        var result = queries.mine(AuthenticatedUser.id(authentication));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok(InstitutionResourceAssembler.toResource(result.getValue(), queries));
    }

    @GetMapping("/payment")
    @Operation(summary = "Estado de pago del servicio y su historial", description = "El pago (simulado) habilita la IA; crear usuarios y cursos no depende de él.")
    public ResponseEntity<?> payment(Authentication authentication) {
        var result = queries.payment(AuthenticatedUser.id(authentication));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        var i = result.getValue().institution();
        return ResponseEntity.ok(new PaymentSummaryResource(i.getPaymentStatus().name(), i.getPaidAt(), BillingPlan.NAME, BillingPlan.AMOUNT,
                BillingPlan.CURRENCY, i.isPaid(), true, result.getValue().payments().stream()
                .map(p -> new PaymentItemResource(p.id(), p.method(), p.amount(), p.currency(), p.status(), p.reference(), p.createdAt())).toList()));
    }

    @PostMapping("/payment")
    @Operation(summary = "Paga el servicio (simulado)", description = "method: CARD, YAPE o TRANSFER. Con CARD se envía un número de tarjeta de prueba que no se guarda; "
            + "terminar en 0002 simula un rechazo. 402 si es rechazado, 409 si ya está pagado.")
    public ResponseEntity<?> pay(@Valid @RequestBody PayResource r, Authentication authentication) {
        var result = commands.pay(AuthenticatedUser.id(authentication), new InstitutionCommandService.PaymentRequest(r.method(), r.cardNumber()));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        var p = result.getValue();
        return ResponseEntity.status(201).body(new PaymentItemResource(p.id(), p.method(), p.amount(), p.currency(), p.status(), p.reference(), p.createdAt()));
    }

    @PostMapping("/users")
    @Operation(summary = "Crea la cuenta de un docente o un alumno de la institución", description = "El alumno recibe un código de alumno (se genera si no se envía).")
    public ResponseEntity<?> createMember(@Valid @RequestBody CreateMemberResource r, Authentication authentication) {
        var result = commands.createMember(AuthenticatedUser.id(authentication),
                new InstitutionCommandService.NewMember(r.fullName(), r.email(), r.role(), r.studentCode()));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        var m = result.getValue();
        return ResponseEntity.status(201).body(new MemberResource(m.userId(), m.fullName(), m.email(), m.role(), m.status(), m.studentCode()));
    }

    @PostMapping("/users/{id}/resend-activation")
    @Operation(summary = "Reenvía el correo de activación a un miembro que aún no definió su contraseña")
    public ResponseEntity<?> resendActivation(@PathVariable UUID id, Authentication authentication) {
        var result = commands.resendMemberActivation(AuthenticatedUser.id(authentication), id);
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok(toResource(result.getValue()));
    }

    @PatchMapping("/users/{id}/status")
    @Operation(summary = "Suspende o reactiva a un docente o alumno de la institución", description = "status: ACTIVE o SUSPENDED. Una cuenta suspendida deja de poder usar su sesión.")
    public ResponseEntity<?> changeMemberStatus(@PathVariable UUID id, @Valid @RequestBody ChangeMemberStatusResource r, Authentication authentication) {
        var result = commands.changeMemberStatus(AuthenticatedUser.id(authentication), id, r.status());
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok(toResource(result.getValue()));
    }

    private static MemberResource toResource(io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.MemberView m) {
        return new MemberResource(m.userId(), m.fullName(), m.email(), m.role(), m.status(), m.studentCode());
    }

    @GetMapping("/users")
    @Operation(summary = "Lista los docentes y alumnos de la institución", description = "Filtro opcional role: TEACHER o STUDENT.")
    public ResponseEntity<?> members(@RequestParam(required = false) String role, Authentication authentication) {
        var result = queries.members(AuthenticatedUser.id(authentication), role);
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok(result.getValue().stream()
                .map(m -> new MemberResource(m.userId(), m.fullName(), m.email(), m.role(), m.status(), m.studentCode())).toList());
    }

    @PostMapping("/courses")
    @Operation(summary = "Crea un curso y le asigna un docente", description = "Materias habilitadas: Historia del Perú, Historia Universal, Filosofía y Psicología.")
    public ResponseEntity<?> createCourse(@Valid @RequestBody CreateInstitutionCourseResource r, Authentication authentication) {
        var result = commands.createCourse(AuthenticatedUser.id(authentication),
                new InstitutionCommandService.NewCourse(r.name(), r.subject(), r.teacherId(), r.code(), r.description()));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.status(201).body(CourseResourceFromDomainAssembler.toResource(result.getValue()));
    }

    @GetMapping("/courses")
    @Operation(summary = "Lista los cursos de la institución con su docente y cantidad de alumnos")
    public ResponseEntity<?> courses(Authentication authentication) {
        var result = queries.courses(AuthenticatedUser.id(authentication));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok(result.getValue().stream().map(c -> new InstitutionCourseResource(c.id(), c.code(), c.name(),
                subjectLabel(c.subject()), c.enrollmentCode(), c.teacherId(), c.teacherName(), c.studentCount())).toList());
    }

    @PutMapping("/courses/{courseId}/teacher")
    @Operation(summary = "Asigna (o cambia) el docente de un curso")
    public ResponseEntity<?> assignTeacher(@PathVariable UUID courseId, @Valid @RequestBody AssignTeacherResource r, Authentication authentication) {
        var result = commands.assignTeacher(AuthenticatedUser.id(authentication), courseId, r.teacherId());
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok(CourseResourceFromDomainAssembler.toResource(result.getValue()));
    }

    @PostMapping("/courses/{courseId}/students")
    @Operation(summary = "Matricula alumnos de la institución en un curso")
    public ResponseEntity<?> enroll(@PathVariable UUID courseId, @Valid @RequestBody EnrollStudentsResource r, Authentication authentication) {
        var result = commands.enrollStudents(AuthenticatedUser.id(authentication), courseId, r.studentIds());
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok(Map.of("enrolled", result.getValue()));
    }

    @GetMapping("/courses/{courseId}/students")
    @Operation(summary = "Alumnos matriculados en un curso de la institución")
    public ResponseEntity<?> courseStudents(@PathVariable UUID courseId, Authentication authentication) {
        var result = queries.courseStudents(AuthenticatedUser.id(authentication), courseId);
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.ok(result.getValue().stream()
                .map(s -> new CourseStudentResource(s.studentId(), s.fullName(), s.email(), s.studentCode())).toList());
    }

    private static String subjectLabel(String subject) {
        return Subject.parse(subject).map(Subject::label).orElse(subject);
    }
}
