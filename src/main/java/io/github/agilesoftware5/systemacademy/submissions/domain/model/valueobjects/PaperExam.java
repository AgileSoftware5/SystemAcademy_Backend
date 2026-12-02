package io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects;

import java.util.UUID;

/** Tipos del flujo de examen resuelto en papel. */
public final class PaperExam {

    private PaperExam() {
    }

    /** Pregunta tal como se le muestra al motor de transcripción para ubicar cada respuesta en el escaneo. */
    public record QuestionRef(UUID id, int position, String stem) {
    }

    /** Lo que el motor leyó para una pregunta. text vacío significa que no encontró respuesta legible. */
    public record TranscribedAnswer(UUID questionId, String text) {
    }

    /** Archivo escaneado original, guardado para que el docente verifique la transcripción. */
    public record PaperFile(String fileName, String contentType, byte[] data) {
    }
}
