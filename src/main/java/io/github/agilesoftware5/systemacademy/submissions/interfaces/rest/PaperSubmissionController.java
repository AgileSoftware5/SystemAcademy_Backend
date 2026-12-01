package io.github.agilesoftware5.systemacademy.submissions.interfaces.rest;

import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.ApplicationErrorHttpMapper;
import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.AuthenticatedUser;
import io.github.agilesoftware5.systemacademy.submissions.application.commandservices.RegisterPaperSubmissionCommandService;
import io.github.agilesoftware5.systemacademy.submissions.application.queryservices.SubmissionPresentationQueryService;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.PaperFile;
import io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.transform.GradingVisibility;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

/** Exámenes resueltos a mano: el docente sube el escaneo y el código del alumno; el sistema transcribe y manda a calificar. */
@RestController
public class PaperSubmissionController {

    private final RegisterPaperSubmissionCommandService registerPaper;
    private final SubmissionPresentationQueryService presentation;
    private final SubmissionResourceFactory resources;

    public PaperSubmissionController(RegisterPaperSubmissionCommandService registerPaper, SubmissionPresentationQueryService presentation,
                                     SubmissionResourceFactory resources) {
        this.registerPaper = registerPaper;
        this.presentation = presentation;
        this.resources = resources;
    }

    @PostMapping(value = "/api/v1/assessments/{assessmentId}/paper-submissions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "Registra un examen resuelto en papel",
            description = "Multipart: studentCode (código del alumno) y file (PDF, PNG o JPG escaneado, hasta 8 MB). La IA transcribe las respuestas y las califica.")
    public ResponseEntity<?> register(@PathVariable UUID assessmentId, @RequestParam String studentCode,
                                      @RequestParam("file") MultipartFile file, Authentication authentication) throws IOException {
        var paperFile = new PaperFile(sanitize(file.getOriginalFilename()), file.getContentType(), file.getBytes());
        var result = registerPaper.handle(new RegisterPaperSubmissionCommandService.Command(
                assessmentId, AuthenticatedUser.id(authentication), studentCode, paperFile));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        return ResponseEntity.status(201).body(resources.toResource(result.getValue(), GradingVisibility.FULL));
    }

    @GetMapping("/api/v1/submissions/{submissionId}/paper-file")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "Descarga el examen escaneado de una entrega en papel")
    public ResponseEntity<?> download(@PathVariable UUID submissionId, Authentication authentication) {
        var result = presentation.paperFile(submissionId, AuthenticatedUser.id(authentication));
        if (result.isFailure()) {
            return ApplicationErrorHttpMapper.toResponse(result.getError());
        }
        var file = result.getValue();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.fileName() + "\"")
                .body(file.data());
    }

    private static String sanitize(String name) {
        String base = name == null || name.isBlank() ? "examen" : name;
        return base.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
