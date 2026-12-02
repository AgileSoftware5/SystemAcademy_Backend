package io.github.agilesoftware5.systemacademy.identity.infrastructure.persistence.adapters;

import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.SessionState;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.UserStatus;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.persistence.assemblers.UserAssembler;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.persistence.repositories.UserJpaRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.model.queries.UserSearchCriteria;
import io.github.agilesoftware5.systemacademy.shared.domain.PageResult;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Adapter: implementa el puerto {@link UserRepository} usando Spring Data JPA. */
@Repository
public class UserRepositoryAdapter implements UserRepository {

    private final UserJpaRepository jpaRepository;

    public UserRepositoryAdapter(UserJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public User save(User user) {
        var saved = jpaRepository.saveAndFlush(UserAssembler.toEntity(user));
        return UserAssembler.toDomain(saved);
    }

    @Override
    public Optional<User> findById(UUID id) {
        return jpaRepository.findById(id).map(UserAssembler::toDomain);
    }

    @Override
    public Optional<User> findByEmail(Email email) {
        return jpaRepository.findByEmail(email.value()).map(UserAssembler::toDomain);
    }

    @Override
    public boolean existsByEmail(Email email) {
        return jpaRepository.existsByEmail(email.value());
    }

    @Override
    public boolean existsByRole(Role role) {
        return jpaRepository.existsByRole(role);
    }

    @Override
    public List<User> findAll() {
        return jpaRepository.findAll().stream().map(UserAssembler::toDomain).toList();
    }

    @Override
    public boolean isActive(UUID id) {
        return jpaRepository.existsByIdAndStatus(id, UserStatus.ACTIVE);
    }

    @Override
    public Optional<SessionState> findSessionState(UUID id) {
        return jpaRepository.findSessionProjection(id)
                .map(p -> new SessionState(p.getStatus() == UserStatus.ACTIVE, p.getPasswordChangedAt()));
    }

    @Override
    public PageResult<User> search(UserSearchCriteria criteria, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));
        var result = jpaRepository.search(criteria.role(), criteria.status(), likePattern(criteria.text()), pageable);
        return new PageResult<>(result.map(UserAssembler::toDomain).getContent(), result.getTotalElements(), page, size);
    }

    private static String likePattern(String text) {
        if (text == null || text.isBlank()) {
            return "%";
        }
        var escaped = text.trim().toLowerCase().replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }

    @Override
    public List<User> findByIdsAndRoleAndStatus(
            List<UUID> ids,
            Role role,
            UserStatus status
    ) {
        return jpaRepository.findByIdInAndRoleAndStatus(ids, role, status)
                .stream()
                .map(UserAssembler::toDomain)
                .toList();
    }
}
