package io.github.agilesoftware5.systemacademy.submissions.infrastructure.paper;

import io.github.agilesoftware5.systemacademy.assessments.application.queryservices.AssessmentQueryService;
import io.github.agilesoftware5.systemacademy.assessments.domain.model.queries.GetAssessmentByIdQuery;
import io.github.agilesoftware5.systemacademy.institutions.application.queryservices.InstitutionQueryService;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.StudentDirectory;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/** Traduce el código de alumno (definido por la institución) al alumno matriculado en el curso de la evaluación. */
@Component
public class InstitutionStudentDirectory implements StudentDirectory {

    private final AssessmentQueryService assessmentQueryService;
    private final InstitutionQueryService institutionQueryService;

    public InstitutionStudentDirectory(AssessmentQueryService assessmentQueryService, InstitutionQueryService institutionQueryService) {
        this.assessmentQueryService = assessmentQueryService;
        this.institutionQueryService = institutionQueryService;
    }

    @Override
    public Optional<UUID> findEnrolledStudentByCode(UUID assessmentId, String studentCode) {
        return assessmentQueryService.handle(new GetAssessmentByIdQuery(assessmentId))
                .flatMap(assessment -> institutionQueryService.findEnrolledStudentByCode(assessment.getCourseId(), studentCode));
    }
}
