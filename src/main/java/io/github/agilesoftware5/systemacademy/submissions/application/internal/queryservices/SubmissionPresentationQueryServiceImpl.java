package io.github.agilesoftware5.systemacademy.submissions.application.internal.queryservices;

import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.submissions.application.queryservices.SubmissionPresentationQueryService;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.PaperFile;
import io.github.agilesoftware5.systemacademy.submissions.domain.repositories.SubmissionRepository;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.AssessmentAccessProvider;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.PaperFileStore;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class SubmissionPresentationQueryServiceImpl implements SubmissionPresentationQueryService {

    private final AssessmentAccessProvider assessmentAccess;
    private final PaperFileStore paperFileStore;
    private final SubmissionRepository submissionRepository;

    public SubmissionPresentationQueryServiceImpl(AssessmentAccessProvider assessmentAccess, PaperFileStore paperFileStore,
                                                  SubmissionRepository submissionRepository) {
        this.assessmentAccess = assessmentAccess;
        this.paperFileStore = paperFileStore;
        this.submissionRepository = submissionRepository;
    }

    @Override
    public Map<UUID, BigDecimal> questionPoints(UUID assessmentId) {
        return assessmentAccess.questionPoints(assessmentId);
    }

    @Override
    public Set<UUID> paperSubmissionIds(Collection<UUID> submissionIds) {
        return submissionIds.isEmpty() ? Set.of() : paperFileStore.submissionsWithPaper(submissionIds);
    }

    @Override
    public Result<PaperFile> paperFile(UUID submissionId, UUID teacherId) {
        var submission = submissionRepository.findById(submissionId).orElse(null);
        if (submission == null || !assessmentAccess.isTaughtBy(submission.getAssessmentId(), teacherId)) {
            return Result.failure(ApplicationError.notFound("entrega no encontrada"));
        }
        return paperFileStore.find(submissionId)
                .map(Result::success)
                .orElseGet(() -> Result.failure(ApplicationError.notFound("esta entrega no tiene un examen escaneado")));
    }
}
