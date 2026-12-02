package io.github.agilesoftware5.systemacademy.submissions.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode;
import io.github.agilesoftware5.systemacademy.submissions.application.commandservices.RegisterPaperSubmissionCommandService.Command;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.PaperFile;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.QuestionRef;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.TranscribedAnswer;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.SubmissionStatus;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.GradingEngineException;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.PaperFileStore;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.StudentDirectory;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.TranscriptionEngine;
import io.github.agilesoftware5.systemacademy.submissions.support.FakeAssessmentAccess;
import io.github.agilesoftware5.systemacademy.submissions.support.InMemorySubmissionRepository;
import io.github.agilesoftware5.systemacademy.submissions.support.StubAiServiceAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** El docente sube un examen escaneado con el código del alumno: se transcribe, se crea la entrega y queda enviada. */
class RegisterPaperSubmissionCommandServiceImplTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};

    private final UUID teacherId = UUID.randomUUID();
    private final UUID assessmentId = UUID.randomUUID();
    private final UUID studentId = UUID.randomUUID();
    private final QuestionRef q1 = new QuestionRef(UUID.randomUUID(), 1, "¿Qué fue la Confederación Perú-Boliviana?");
    private final QuestionRef q2 = new QuestionRef(UUID.randomUUID(), 2, "¿Qué es el imperativo categórico?");

    private InMemorySubmissionRepository repository;
    private FakeAssessmentAccess access;
    private final Map<String, UUID> directory = new HashMap<>();
    private final Map<UUID, PaperFile> store = new HashMap<>();
    private List<TranscribedAnswer> transcription;
    private RegisterPaperSubmissionCommandServiceImpl service;

    private final StubAiServiceAccess aiAccess = StubAiServiceAccess.enabled();

    @BeforeEach
    void setUp() {
        repository = new InMemorySubmissionRepository();
        access = new FakeAssessmentAccess(teacherId);
        access.refs.addAll(List.of(q1, q2));
        directory.put("A0001", studentId);
        transcription = List.of(new TranscribedAnswer(q1.id(), "Unió Perú y Bolivia entre 1836 y 1839"),
                new TranscribedAnswer(q2.id(), "Obrar según una máxima universalizable"));

        StudentDirectory students = (assessment, code) -> Optional.ofNullable(directory.get(code.trim().toUpperCase()));
        TranscriptionEngine engine = (file, questions) -> transcription;
        PaperFileStore files = new PaperFileStore() {
            @Override
            public void save(UUID submissionId, PaperFile file, UUID uploadedBy) {
                store.put(submissionId, file);
            }

            @Override
            public Optional<PaperFile> find(UUID submissionId) {
                return Optional.ofNullable(store.get(submissionId));
            }

            @Override
            public Set<UUID> submissionsWithPaper(Collection<UUID> ids) {
                Set<UUID> found = new HashSet<>(ids);
                found.retainAll(store.keySet());
                return found;
            }
        };
        service = new RegisterPaperSubmissionCommandServiceImpl(repository, access, students, engine, files, aiAccess);
    }

    private Command command(String code, PaperFile file) {
        return new Command(assessmentId, teacherId, code, file);
    }

    private PaperFile png() {
        return new PaperFile("examen.png", "image/png", PNG);
    }

    @Test
    void createsTheStudentsSubmissionWithOneAnswerPerQuestionAndSendsItToGrading() {
        var result = service.handle(command("a0001", png()));

        assertTrue(result.isSuccess(), () -> String.valueOf(result.getError()));
        var submission = result.getValue();
        assertEquals(studentId, submission.getStudentId());
        assertEquals(SubmissionStatus.SUBMITTED, submission.getStatus());
        assertEquals(2, submission.getAnswers().size());
        assertEquals("Unió Perú y Bolivia entre 1836 y 1839", submission.getAnswers().get(0).getAnswerText());
        assertTrue(store.containsKey(submission.getId()));
    }

    @Test
    void aQuestionTheEngineCouldNotReadIsStillGradedAsUnanswered() {
        transcription = List.of(new TranscribedAnswer(q1.id(), "Respuesta de la 1"), new TranscribedAnswer(q2.id(), "  "));

        var submission = service.handle(command("A0001", png())).getValue();

        assertEquals(2, submission.getAnswers().size());
        assertEquals(RegisterPaperSubmissionCommandServiceImpl.NO_ANSWER_TEXT, submission.getAnswers().get(1).getAnswerText());
    }

    @Test
    void unknownStudentCodeIsNotFound() {
        var result = service.handle(command("ZZZ999", png()));

        assertTrue(result.isFailure());
        assertEquals(ApplicationErrorCode.NOT_FOUND, result.getError().code());
        assertTrue(store.isEmpty());
    }

    @Test
    void onlyTheTeacherOfTheAssessmentCanUploadIt() {
        var result = service.handle(new Command(assessmentId, UUID.randomUUID(), "A0001", png()));

        assertEquals(ApplicationErrorCode.FORBIDDEN, result.getError().code());
    }

    @Test
    void aDraftAssessmentCannotReceiveSubmissions() {
        access.published = false;

        assertEquals(ApplicationErrorCode.BUSINESS_RULE_VIOLATION, service.handle(command("A0001", png())).getError().code());
    }

    @Test
    void aStudentWhoAlreadySubmittedCannotHaveASecondOne() {
        assertTrue(service.handle(command("A0001", png())).isSuccess());

        var second = service.handle(command("A0001", png()));

        assertEquals(ApplicationErrorCode.CONFLICT, second.getError().code());
    }

    @Test
    void rejectsFilesThatAreNotPdfPngOrJpg() {
        var gif = new PaperFile("x.gif", "image/gif", new byte[]{'G', 'I', 'F', '8', '9', 'a'});
        var fakePng = new PaperFile("x.png", "image/png", "no es una imagen".getBytes());
        var empty = new PaperFile("x.png", "image/png", new byte[0]);

        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, service.handle(command("A0001", gif)).getError().code());
        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, service.handle(command("A0001", fakePng)).getError().code());
        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, service.handle(command("A0001", empty)).getError().code());
        assertEquals(ApplicationErrorCode.VALIDATION_ERROR, service.handle(command("A0001", null)).getError().code());
    }

    @Test
    void acceptsPdfAndJpgBySignature() {
        var pdf = new PaperFile("x.pdf", "application/pdf", "%PDF-1.4 ...".getBytes());
        assertTrue(service.handle(command("A0001", pdf)).isSuccess());

        directory.put("A0002", UUID.randomUUID());
        var jpg = new PaperFile("x.jpg", "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0});
        assertTrue(service.handle(command("A0002", jpg)).isSuccess());
    }

    @Test
    void aTranscriptionFailureLeavesNoSubmissionBehind() {
        TranscriptionEngine failing = (file, questions) -> {
            throw new GradingEngineException("el servicio de IA no responde");
        };
        var failingService = new RegisterPaperSubmissionCommandServiceImpl(repository, access,
                (a, c) -> Optional.of(studentId), failing, new PaperFileStore() {
            public void save(UUID s, PaperFile f, UUID u) {
                store.put(s, f);
            }

            public Optional<PaperFile> find(UUID s) {
                return Optional.empty();
            }

            public Set<UUID> submissionsWithPaper(Collection<UUID> ids) {
                return Set.of();
            }
        }, StubAiServiceAccess.enabled());

        var result = failingService.handle(command("A0001", png()));

        assertTrue(result.isFailure());
        assertTrue(result.getError().message().contains("no se pudo leer el examen"));
        assertFalse(repository.existsByAssessmentIdAndStudentId(assessmentId, studentId));
        assertTrue(store.isEmpty());
    }

    @Test
    void anUnpaidInstitutionCannotRegisterPaperExams() {
        aiAccess.enabled = false;

        var result = service.handle(command("A0001", png()));

        assertTrue(result.isFailure());
        assertEquals(io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode.PAYMENT_REQUIRED, result.getError().code());
        assertFalse(repository.existsByAssessmentIdAndStudentId(assessmentId, studentId));
        assertTrue(store.isEmpty());
    }
}
