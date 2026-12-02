package io.github.agilesoftware5.systemacademy.institutions.infrastructure.persistence;

import io.github.agilesoftware5.systemacademy.institutions.domain.model.aggregates.Institution;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.CourseStudentView;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionCourseView;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionMember;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionStatus;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.MemberView;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.PaymentRecord;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.PaymentStatus;
import io.github.agilesoftware5.systemacademy.institutions.domain.repositories.InstitutionRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistencia de instituciones con JDBC: el módulo es de escritura simple y las consultas cruzan usuarios,
 * cursos y matrículas (mismo enfoque que el módulo de analítica).
 */
@Repository
public class JdbcInstitutionRepository implements InstitutionRepository {

    private static final String SELECT = "SELECT id, name, kind, address, phone, contact_email, owner_user_id, status, ruc, "
            + "rejection_reason, created_at, validated_at, validated_by, payment_status, paid_at FROM institutions";

    private final JdbcTemplate jdbc;

    public JdbcInstitutionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<Institution> MAPPER = (rs, n) -> new RowMapperHelper().map(rs);

    @Override
    public Institution save(Institution i) {
        int updated = jdbc.update("UPDATE institutions SET status = ?, ruc = ?, rejection_reason = ?, validated_at = ?, validated_by = ?, payment_status = ?, paid_at = ? WHERE id = ?",
                i.getStatus().name(), i.getRuc(), i.getRejectionReason(), ts(i.getValidatedAt()), i.getValidatedBy(),
                i.getPaymentStatus().name(), ts(i.getPaidAt()), i.getId());
        if (updated == 0) {
            jdbc.update("INSERT INTO institutions (id, name, kind, address, phone, contact_email, owner_user_id, status, ruc, "
                            + "rejection_reason, created_at, validated_at, validated_by, payment_status, paid_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    i.getId(), i.getName(), i.getKind(), i.getAddress(), i.getPhone(), i.getContactEmail(), i.getOwnerUserId(),
                    i.getStatus().name(), i.getRuc(), i.getRejectionReason(), ts(i.getCreatedAt()), ts(i.getValidatedAt()), i.getValidatedBy(),
                    i.getPaymentStatus().name(), ts(i.getPaidAt()));
        }
        return i;
    }

    @Override
    public Optional<Institution> findById(UUID id) {
        return jdbc.query(SELECT + " WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    @Override
    public Optional<Institution> findByOwner(UUID ownerUserId) {
        return jdbc.query(SELECT + " WHERE owner_user_id = ?", MAPPER, ownerUserId).stream().findFirst();
    }

    @Override
    public List<Institution> findAll(InstitutionStatus status) {
        if (status == null) {
            return jdbc.query(SELECT + " ORDER BY created_at DESC", MAPPER);
        }
        return jdbc.query(SELECT + " WHERE status = ? ORDER BY created_at DESC", MAPPER, status.name());
    }

    @Override
    public boolean existsByRuc(String ruc) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM institutions WHERE ruc = ?", Integer.class, ruc);
        return n != null && n > 0;
    }

    @Override
    public void addMember(UUID userId, UUID institutionId, String studentCode) {
        jdbc.update("INSERT INTO institution_members (user_id, institution_id, student_code) VALUES (?,?,?)", userId, institutionId, studentCode);
    }

    @Override
    public Optional<InstitutionMember> findMember(UUID userId) {
        return jdbc.query("SELECT user_id, institution_id, student_code FROM institution_members WHERE user_id = ?",
                (rs, n) -> new InstitutionMember(rs.getObject("user_id", UUID.class), rs.getObject("institution_id", UUID.class),
                        rs.getString("student_code")), userId).stream().findFirst();
    }

    @Override
    public boolean existsStudentCode(UUID institutionId, String studentCode) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM institution_members WHERE institution_id = ? AND upper(student_code) = upper(?)",
                Integer.class, institutionId, studentCode);
        return n != null && n > 0;
    }

    @Override
    public int countStudents(UUID institutionId) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM institution_members WHERE institution_id = ? AND student_code IS NOT NULL",
                Integer.class, institutionId);
        return n == null ? 0 : n;
    }

    @Override
    public Optional<UUID> findStudentIdByCode(UUID institutionId, String studentCode) {
        return jdbc.query("SELECT user_id FROM institution_members WHERE institution_id = ? AND upper(student_code) = upper(?)",
                (rs, n) -> rs.getObject("user_id", UUID.class), institutionId, studentCode.trim()).stream().findFirst();
    }

    @Override
    public List<MemberView> listMembers(UUID institutionId, String role) {
        String sql = "SELECT u.id, u.full_name, u.email, u.role, u.status, m.student_code FROM institution_members m "
                + "JOIN users u ON u.id = m.user_id WHERE m.institution_id = ?" + (role == null ? "" : " AND u.role = ?")
                + " ORDER BY u.full_name";
        RowMapper<MemberView> mapper = (rs, n) -> new MemberView(rs.getObject("id", UUID.class), rs.getString("full_name"),
                rs.getString("email"), rs.getString("role"), rs.getString("status"), rs.getString("student_code"));
        return role == null ? jdbc.query(sql, mapper, institutionId) : jdbc.query(sql, mapper, institutionId, role);
    }

    @Override
    public List<InstitutionCourseView> listCourses(UUID institutionId) {
        return jdbc.query("SELECT c.id, c.code, c.name, c.subject, c.enrollment_code, c.instructor_id, t.full_name AS teacher_name, "
                        + "(SELECT count(*) FROM enrollments e WHERE e.course_id = c.id AND e.status = 'ACTIVE') AS students "
                        + "FROM courses c JOIN users t ON t.id = c.instructor_id WHERE c.institution_id = ? ORDER BY c.created_at DESC",
                (rs, n) -> new InstitutionCourseView(rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("name"),
                        rs.getString("subject"), rs.getString("enrollment_code"), rs.getObject("instructor_id", UUID.class),
                        rs.getString("teacher_name"), rs.getInt("students")), institutionId);
    }

    @Override
    public Optional<UUID> findCourseInstitution(UUID courseId) {
        return jdbc.query("SELECT institution_id FROM courses WHERE id = ? AND institution_id IS NOT NULL",
                (rs, n) -> rs.getObject("institution_id", UUID.class), courseId).stream().findFirst();
    }

    @Override
    public List<CourseStudentView> listCourseStudents(UUID courseId) {
        return jdbc.query("SELECT u.id, u.full_name, u.email, m.student_code FROM enrollments e JOIN users u ON u.id = e.student_id "
                        + "LEFT JOIN institution_members m ON m.user_id = u.id WHERE e.course_id = ? AND e.status = 'ACTIVE' ORDER BY u.full_name",
                (rs, n) -> new CourseStudentView(rs.getObject("id", UUID.class), rs.getString("full_name"), rs.getString("email"),
                        rs.getString("student_code")), courseId);
    }

    @Override
    public Optional<String[]> findOwnerContact(UUID userId) {
        return jdbc.query("SELECT full_name, email FROM users WHERE id = ?",
                (rs, n) -> new String[]{rs.getString("full_name"), rs.getString("email")}, userId).stream().findFirst();
    }

    @Override
    public java.util.Map<UUID, String> studentCodes(List<UUID> userIds) {
        java.util.Map<UUID, String> codes = new java.util.HashMap<>();
        if (userIds.isEmpty()) {
            return codes;
        }
        String marks = String.join(",", java.util.Collections.nCopies(userIds.size(), "?"));
        jdbc.query("SELECT user_id, student_code FROM institution_members WHERE student_code IS NOT NULL AND user_id IN (" + marks + ")",
                rs -> {
                    codes.put(rs.getObject("user_id", UUID.class), rs.getString("student_code"));
                }, userIds.toArray());
        return codes;
    }

    @Override
    public void addPayment(PaymentRecord p) {
        jdbc.update("INSERT INTO institution_payments (id, institution_id, method, amount, currency, status, reference, created_at, created_by) VALUES (?,?,?,?,?,?,?,?,?)",
                p.id(), p.institutionId(), p.method(), p.amount(), p.currency(), p.status(), p.reference(), ts(p.createdAt()), p.createdBy());
    }

    @Override
    public List<PaymentRecord> listPayments(UUID institutionId) {
        return jdbc.query("SELECT id, institution_id, method, amount, currency, status, reference, created_at, created_by FROM institution_payments "
                        + "WHERE institution_id = ? ORDER BY created_at DESC",
                (rs, n) -> new PaymentRecord(rs.getObject("id", UUID.class), rs.getObject("institution_id", UUID.class), rs.getString("method"),
                        rs.getBigDecimal("amount"), rs.getString("currency"), rs.getString("status"), rs.getString("reference"),
                        rs.getTimestamp("created_at").toInstant(), rs.getObject("created_by", UUID.class)), institutionId);
    }

    private static Timestamp ts(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    /** Traduce una fila de institutions al agregado. */
    private static final class RowMapperHelper {
        Institution map(ResultSet rs) throws SQLException {
            Timestamp validatedAt = rs.getTimestamp("validated_at");
            Timestamp paidAt = rs.getTimestamp("paid_at");
            return Institution.fromPersistence(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("kind"),
                    rs.getString("address"), rs.getString("phone"), rs.getString("contact_email"),
                    rs.getObject("owner_user_id", UUID.class), InstitutionStatus.valueOf(rs.getString("status")), rs.getString("ruc"),
                    rs.getString("rejection_reason"), rs.getTimestamp("created_at").toInstant(),
                    validatedAt == null ? null : validatedAt.toInstant(), rs.getObject("validated_by", UUID.class),
                    PaymentStatus.valueOf(rs.getString("payment_status")), paidAt == null ? null : paidAt.toInstant());
        }
    }
}
