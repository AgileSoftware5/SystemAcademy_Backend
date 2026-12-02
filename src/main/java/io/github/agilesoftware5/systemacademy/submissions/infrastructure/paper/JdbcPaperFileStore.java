package io.github.agilesoftware5.systemacademy.submissions.infrastructure.paper;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.PaperFile;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.PaperFileStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Guarda el escaneo original en la base (bytea) junto a la entrega que originó. */
@Component
public class JdbcPaperFileStore implements PaperFileStore {

    private final JdbcTemplate jdbc;

    public JdbcPaperFileStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(UUID submissionId, PaperFile file, UUID uploadedBy) {
        jdbc.update("INSERT INTO paper_files (submission_id, file_name, content_type, data, uploaded_by) VALUES (?,?,?,?,?)",
                submissionId, file.fileName(), file.contentType(), file.data(), uploadedBy);
    }

    @Override
    public Optional<PaperFile> find(UUID submissionId) {
        return jdbc.query("SELECT file_name, content_type, data FROM paper_files WHERE submission_id = ?",
                (rs, n) -> new PaperFile(rs.getString("file_name"), rs.getString("content_type"), rs.getBytes("data")), submissionId)
                .stream().findFirst();
    }

    @Override
    public Set<UUID> submissionsWithPaper(Collection<UUID> submissionIds) {
        String marks = String.join(",", Collections.nCopies(submissionIds.size(), "?"));
        Set<UUID> found = new HashSet<>();
        jdbc.query("SELECT submission_id FROM paper_files WHERE submission_id IN (" + marks + ")",
                rs -> {
                    found.add(rs.getObject("submission_id", UUID.class));
                }, submissionIds.toArray());
        return found;
    }
}
