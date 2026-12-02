package io.github.agilesoftware5.systemacademy.submissions.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.submissions.application.commandservices.RegisterPaperSubmissionCommandService;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.aggregates.Submission;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.entities.Answer;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.TranscribedAnswer;
import io.github.agilesoftware5.systemacademy.submissions.domain.repositories.SubmissionRepository;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.AiServiceAccess;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.AssessmentAccessProvider;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.GradingEngineException;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.PaperFileStore;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.StudentDirectory;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.TranscriptionEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RegisterPaperSubmissionCommandServiceImpl implements RegisterPaperSubmissionCommandService {

    private static final Logger log = LoggerFactory.getLogger(RegisterPaperSubmissionCommandServiceImpl.class);
    static final long MAX_FILE_BYTES = 8L * 1024 * 1024;
    static final String NO_ANSWER_TEXT = "[Sin respuesta legible en el examen escaneado]";
    private static final Set<String> TYPES = Set.of("application/pdf", "image/png", "image/jpeg");

    private final SubmissionRepository submissionRepository;
    private final AssessmentAccessProvider assessmentAccess;
    private final StudentDirectory studentDirectory;
    private final TranscriptionEngine transcriptionEngine;
    private final PaperFileStore paperFileStore;
    private final AiServiceAccess aiAccess;

    public RegisterPaperSubmissionCommandServiceImpl(SubmissionRepository submissionRepository, AssessmentAccessProvider assessmentAccess,
                                                     StudentDirectory studentDirectory, TranscriptionEngine transcriptionEngine,
                                                     PaperFileStore paperFileStore, AiServiceAccess aiAccess) {
        this.submissionRepository = submissionRepository;
        this.assessmentAccess = assessmentAccess;
        this.studentDirectory = studentDirectory;
        this.transcriptionEngine = transcriptionEngine;
        this.paperFileStore = paperFileStore;
        this.aiAccess = aiAccess;
    }

    @Override
    @Transactional
    public Result<Submission> handle(Command command) {
        if (!assessmentAccess.isTaughtBy(command.assessmentId(), command.teacherId())) {
            return Result.failure(ApplicationError.forbidden("no eres el docente de esta evaluación"));
        }
        if (!assessmentAccess.isPublishedOrClosed(command.assessmentId())) {
            return Result.failure(ApplicationError.businessRuleViolation("la evaluación todavía es un borrador"));
        }
        if (!aiAccess.isEnabledForAssessment(command.assessmentId())) {
            return Result.failure(ApplicationError.paymentRequired(
                    "la institución aún no pagó el servicio: la lectura de exámenes en papel con IA está deshabilitada"));
        }
        var file = command.file();
        if (file == null || file.data() == null || file.data().length == 0) {
            return Result.failure(ApplicationError.validationError("adjunta el examen escaneado (PDF, PNG o JPG)"));
        }
        if (file.data().length > MAX_FILE_BYTES) {
            return Result.failure(ApplicationError.validationError("el archivo supera los 8 MB"));
        }
        if (!TYPES.contains(file.contentType() == null ? "" : file.contentType().toLowerCase()) || !matchesSignature(file.contentType(), file.data())) {
            return Result.failure(ApplicationError.validationError("el archivo debe ser un PDF, PNG o JPG válido"));
        }
        if (command.studentCode() == null || command.studentCode().isBlank()) {
            return Result.failure(ApplicationError.validationError("indica el código del alumno"));
        }
        UUID studentId = studentDirectory.findEnrolledStudentByCode(command.assessmentId(), command.studentCode()).orElse(null);
        if (studentId == null) {
            return Result.failure(ApplicationError.notFound("no hay un alumno matriculado en este curso con el código " + command.studentCode().trim()));
        }
        if (submissionRepository.existsByAssessmentIdAndStudentId(command.assessmentId(), studentId)) {
            return Result.failure(ApplicationError.conflict("este alumno ya tiene una entrega en esta evaluación"));
        }

        var questions = assessmentAccess.questionRefs(command.assessmentId());
        Map<UUID, String> transcribed;
        try {
            transcribed = transcriptionEngine.transcribe(file, questions).stream()
                    .filter(a -> a.questionId() != null && a.text() != null)
                    .collect(Collectors.toMap(TranscribedAnswer::questionId, a -> a.text().trim(), (a, b) -> a));
        } catch (GradingEngineException ex) {
            log.warn("no se pudo transcribir el examen en papel assessmentId={}: {}", command.assessmentId(), ex.getMessage());
            return Result.failure(ApplicationError.unexpected("no se pudo leer el examen escaneado: " + ex.getMessage()));
        }

        var submission = Submission.start(command.assessmentId(), studentId);
        for (var question : questions) {
            String text = transcribed.getOrDefault(question.id(), "");
            submission.addAnswer(Answer.create(submission.getId(), question.id(), text.isBlank() ? NO_ANSWER_TEXT : text));
        }
        submission.submit();
        var saved = submissionRepository.save(submission);
        paperFileStore.save(saved.getId(), file, command.teacherId());
        log.info("examen en papel registrado submissionId={} assessmentId={} studentId={}", saved.getId(), command.assessmentId(), studentId);
        return Result.success(saved);
    }

    /** Evita aceptar cualquier archivo con una extensión engañosa: se comprueba la firma real del contenido. */
    static boolean matchesSignature(String contentType, byte[] data) {
        if (data.length < 4) {
            return false;
        }
        return switch (contentType.toLowerCase()) {
            case "application/pdf" -> data[0] == '%' && data[1] == 'P' && data[2] == 'D' && data[3] == 'F';
            case "image/png" -> (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G';
            case "image/jpeg" -> (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8;
            default -> false;
        };
    }
}
