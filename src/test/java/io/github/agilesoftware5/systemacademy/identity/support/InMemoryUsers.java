package io.github.agilesoftware5.systemacademy.identity.support;

import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.queries.UserSearchCriteria;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.SessionState;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.UserStatus;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.shared.domain.PageResult;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class InMemoryUsers implements UserRepository {

    private final Map<UUID, User> users = new LinkedHashMap<>();

    @Override
    public User save(User user) {
        users.put(user.getId(), user);
        return user;
    }

    @Override
    public Optional<User> findById(UUID id) {
        return Optional.ofNullable(users.get(id));
    }

    @Override
    public Optional<User> findByEmail(Email email) {
        return users.values().stream().filter(u -> u.getEmail().equals(email)).findFirst();
    }

    @Override
    public boolean existsByEmail(Email email) {
        return findByEmail(email).isPresent();
    }

    @Override
    public boolean existsByRole(Role role) {
        return users.values().stream().anyMatch(u -> u.getRole() == role);
    }

    @Override
    public List<User> findAll() {
        return new ArrayList<>(users.values());
    }

    @Override
    public boolean isActive(UUID id) {
        return findById(id).map(User::isActive).orElse(false);
    }

    @Override
    public Optional<SessionState> findSessionState(UUID id) {
        return findById(id).map(u -> new SessionState(u.isActive(), u.getPasswordChangedAt()));
    }

    @Override
    public PageResult<User> search(UserSearchCriteria criteria, int page, int size) {
        return new PageResult<>(findAll(), users.size(), page, size);
    }

    @Override
    public List<User> findByIdsAndRoleAndStatus(List<UUID> ids, Role role, UserStatus status) {
        return users.values().stream().filter(u -> ids.contains(u.getId()) && u.getRole() == role && u.getStatus() == status).toList();
    }
}
