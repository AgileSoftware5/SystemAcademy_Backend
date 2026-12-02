package io.github.agilesoftware5.systemacademy.courses.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.courses.application.commandservices.ManageCourseMembersCommandService;
import io.github.agilesoftware5.systemacademy.courses.domain.model.aggregates.Course;
import io.github.agilesoftware5.systemacademy.courses.domain.model.aggregates.Enrollment;
import io.github.agilesoftware5.systemacademy.courses.domain.repositories.CourseRepository;
import io.github.agilesoftware5.systemacademy.courses.domain.repositories.EnrollmentRepository;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class ManageCourseMembersCommandServiceImpl implements ManageCourseMembersCommandService {

    private static final Logger log = LoggerFactory.getLogger(ManageCourseMembersCommandServiceImpl.class);

    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;

    public ManageCourseMembersCommandServiceImpl(CourseRepository courseRepository, EnrollmentRepository enrollmentRepository) {
        this.courseRepository = courseRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    @Override
    public Result<Course> assignInstructor(UUID courseId, UUID instructorId) {
        var course = courseRepository.findById(courseId).orElse(null);
        if (course == null) {
            return Result.failure(ApplicationError.notFound("curso no encontrado"));
        }
        course.reassignInstructor(instructorId);
        var saved = courseRepository.save(course);
        log.info("docente asignado courseId={} instructorId={}", courseId, instructorId);
        return Result.success(saved);
    }

    @Override
    public Result<Enrollment> enrollStudent(UUID courseId, UUID studentId) {
        var course = courseRepository.findById(courseId).orElse(null);
        if (course == null || !course.isActive()) {
            return Result.failure(ApplicationError.notFound("curso no encontrado"));
        }
        var existing = enrollmentRepository.findByCourseIdAndStudentId(courseId, studentId);
        if (existing.isPresent()) {
            return Result.success(existing.get());
        }
        var saved = enrollmentRepository.save(Enrollment.enroll(courseId, studentId));
        log.info("alumno matriculado por la institución courseId={} studentId={}", courseId, studentId);
        return Result.success(saved);
    }
}
