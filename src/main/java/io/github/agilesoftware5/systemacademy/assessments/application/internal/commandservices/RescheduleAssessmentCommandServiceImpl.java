package io.github.agilesoftware5.systemacademy.assessments.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.assessments.application.commandservices.RescheduleAssessmentCommandService;
import io.github.agilesoftware5.systemacademy.assessments.domain.model.aggregates.Assessment;
import io.github.agilesoftware5.systemacademy.assessments.domain.model.commands.RescheduleAssessmentCommand;
import io.github.agilesoftware5.systemacademy.assessments.domain.repositories.AssessmentRepository;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class RescheduleAssessmentCommandServiceImpl implements RescheduleAssessmentCommandService {

    private static final Logger log = LoggerFactory.getLogger(RescheduleAssessmentCommandServiceImpl.class);

    private final AssessmentRepository assessmentRepository;
    private final CourseOwnershipGuard courseOwnershipGuard;

    public RescheduleAssessmentCommandServiceImpl(AssessmentRepository assessmentRepository, CourseOwnershipGuard courseOwnershipGuard) {
        this.assessmentRepository = assessmentRepository;
        this.courseOwnershipGuard = courseOwnershipGuard;
    }

    @Override
    public Result<Assessment> handle(RescheduleAssessmentCommand command) {
        log.debug("reprogramando evaluación id={} teacherId={}", command.assessmentId(), command.teacherId());

        var assessment = assessmentRepository.findById(command.assessmentId()).orElse(null);
        if (assessment == null) {
            return Result.failure(ApplicationError.notFound("evaluación no encontrada"));
        }

        var ownership = courseOwnershipGuard.ensureOwner(assessment.getCourseId(), command.teacherId());
        if (ownership.isFailure()) {
            log.warn("intento de reprogramar evaluación ajena: assessmentId={} teacherId={}", command.assessmentId(), command.teacherId());
            return Result.failure(ownership.getError());
        }

        try {
            assessment.reschedule(command.opensAt(), command.closesAt(), Instant.now());
            var saved = assessmentRepository.save(assessment);
            log.info("evaluación reprogramada id={} opensAt={} closesAt={}", saved.getId(), saved.getOpensAt(), saved.getClosesAt());
            return Result.success(saved);
        } catch (IllegalArgumentException ex) {
            return Result.failure(ApplicationError.validationError(ex.getMessage()));
        } catch (IllegalStateException ex) {
            return Result.failure(ApplicationError.businessRuleViolation(ex.getMessage()));
        }
    }
}
