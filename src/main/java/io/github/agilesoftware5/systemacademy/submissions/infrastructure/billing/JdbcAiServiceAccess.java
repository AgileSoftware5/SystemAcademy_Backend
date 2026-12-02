package io.github.agilesoftware5.systemacademy.submissions.infrastructure.billing;

import io.github.agilesoftware5.systemacademy.submissions.domain.services.AiServiceAccess;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Consulta de solo lectura al estado de pago de la institución dueña del curso (mismo enfoque JDBC que analítica). */
@Component
public class JdbcAiServiceAccess implements AiServiceAccess {

    private final JdbcTemplate jdbc;

    public JdbcAiServiceAccess(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean isEnabledForAssessment(UUID assessmentId) {
        // Sin institución (curso creado por un docente) la IA siempre está habilitada; con institución, solo si está PAGADA.
        List<String> status = jdbc.query("SELECT i.payment_status FROM assessments a JOIN courses c ON c.id = a.course_id "
                + "JOIN institutions i ON i.id = c.institution_id WHERE a.id = ?", (rs, n) -> rs.getString(1), assessmentId);
        return status.isEmpty() || "PAID".equals(status.get(0));
    }

    @Override
    public List<UUID> submissionsAwaitingAi(UUID institutionId) {
        return jdbc.query("SELECT s.id FROM submissions s JOIN assessments a ON a.id = s.assessment_id JOIN courses c ON c.id = a.course_id "
                + "WHERE c.institution_id = ? AND s.status = 'SUBMITTED' ORDER BY s.submitted_at", (rs, n) -> rs.getObject(1, UUID.class), institutionId);
    }
}
