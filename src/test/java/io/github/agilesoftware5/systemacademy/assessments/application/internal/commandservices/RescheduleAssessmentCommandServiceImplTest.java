package io.github.agilesoftware5.systemacademy.assessments.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.assessments.domain.model.aggregates.Assessment;
import io.github.agilesoftware5.systemacademy.assessments.domain.model.commands.RescheduleAssessmentCommand;
import io.github.agilesoftware5.systemacademy.assessments.domain.repositories.AssessmentRepository;
import io.github.agilesoftware5.systemacademy.courses.application.queryservices.CourseQueryService;
import io.github.agilesoftware5.systemacademy.courses.domain.model.aggregates.Course;
import io.github.agilesoftware5.systemacademy.courses.domain.model.queries.GetCourseByIdQuery;
import io.github.agilesoftware5.systemacademy.courses.domain.model.queries.ListCoursesByInstructorQuery;
import io.github.agilesoftware5.systemacademy.courses.domain.model.queries.ListCoursesByStudentQuery;
import io.github.agilesoftware5.systemacademy.courses.domain.model.valueobjects.CourseStatus;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RescheduleAssessmentCommandServiceImplTest {

    private final UUID teacherId = UUID.randomUUID();
    private final Instant now = Instant.now();
    private final Instant opensAt = now.plus(Duration.ofDays(1));
    private final Instant closesAt = opensAt.plus(Duration.ofHours(2));
    private final Map<UUID, Assessment> store = new HashMap<>();
    private RescheduleAssessmentCommandServiceImpl service;
    private Assessment assessment;

    @BeforeEach
    void setUp() {
        Course course = Course.fromPersistence(UUID.randomUUID(), teacherId, teacherId,
                "POO-101", "POO", null, "ABC123", CourseStatus.ACTIVE, null, null);
        service = new RescheduleAssessmentCommandServiceImpl(new InMemoryRepo(),
                new CourseOwnershipGuard(new SingleCourseQueryService(course)));
        assessment = Assessment.create(course.getId(), "Parcial", null);
        assessment.addOpenQuestion("¿Qué es la encapsulación?", "modelo", null, List.of("oculta estado"));
        store.put(assessment.getId(), assessment);
    }

    private RescheduleAssessmentCommand cmd(UUID id, UUID who, Instant opens, Instant closes) {
        return new RescheduleAssessmentCommand(id, who, opens, closes);
    }

    @Test
    void teacherMovesTheStartOfAPublishedAssessment() {
        assessment.publish(opensAt, closesAt);
        Instant newOpens = opensAt.plus(Duration.ofHours(3));
        Instant newCloses = closesAt.plus(Duration.ofHours(3));

        var result = service.handle(cmd(assessment.getId(), teacherId, newOpens, newCloses));

        assertTrue(result.isSuccess());
        assertEquals(newOpens, store.get(assessment.getId()).getOpensAt());
        assertEquals(newCloses, store.get(assessment.getId()).getClosesAt());
    }

    @Test
    void aDraftCanBeRescheduledToo() {
        var result = service.handle(cmd(assessment.getId(), teacherId, opensAt, closesAt));

        assertTrue(result.isSuccess());
        assertEquals(opensAt, store.get(assessment.getId()).getOpensAt());
    }

    @Test
    void closeMustBeAfterOpen() {
        var result = service.handle(cmd(assessment.getId(), teacherId, closesAt, opensAt));

        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, result.getError().code());
    }

    @Test
    void aPublishedAssessmentCannotBeMovedIntoThePast() {
        assessment.publish(opensAt, closesAt);

        var result = service.handle(cmd(assessment.getId(), teacherId, now.minus(Duration.ofDays(2)), now.minus(Duration.ofDays(1))));

        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, result.getError().code());
        assertEquals(opensAt, store.get(assessment.getId()).getOpensAt());
    }

    @Test
    void aClosedAssessmentCannotBeRescheduled() {
        assessment.publish(opensAt, closesAt);
        assessment.close();

        var result = service.handle(cmd(assessment.getId(), teacherId, opensAt, closesAt));

        assertEquals(ApplicationErrorCode.BUSINESS_RULE_VIOLATION, result.getError().code());
    }

    @Test
    void bothDatesAreRequired() {
        assertThrows(IllegalArgumentException.class, () -> assessment.reschedule(null, closesAt, now));
        assertThrows(IllegalArgumentException.class, () -> assessment.reschedule(opensAt, null, now));
    }

    @Test
    void onlyTheCourseTeacherCanReschedule() {
        var result = service.handle(cmd(assessment.getId(), UUID.randomUUID(), opensAt, closesAt));

        assertEquals(ApplicationErrorCode.FORBIDDEN, result.getError().code());
    }

    @Test
    void unknownAssessmentIsNotFound() {
        var result = service.handle(cmd(UUID.randomUUID(), teacherId, opensAt, closesAt));

        assertEquals(ApplicationErrorCode.NOT_FOUND, result.getError().code());
    }

    private class InMemoryRepo implements AssessmentRepository {
        @Override public Assessment save(Assessment a) { store.put(a.getId(), a); return a; }
        @Override public Optional<Assessment> findById(UUID id) { return Optional.ofNullable(store.get(id)); }
        @Override public List<Assessment> findByCourseId(UUID courseId) {
            return store.values().stream().filter(a -> a.getCourseId().equals(courseId)).toList();
        }
        @Override public void delete(Assessment a) { store.remove(a.getId()); }
    }

    private record SingleCourseQueryService(Course course) implements CourseQueryService {
        @Override public Optional<Course> handle(GetCourseByIdQuery q) { return Optional.of(course).filter(c -> c.getId().equals(q.courseId())); }
        @Override public List<Course> handle(ListCoursesByInstructorQuery q) { return List.of(course); }
        @Override public List<Course> handle(ListCoursesByStudentQuery q) { return List.of(); }
    }
}
