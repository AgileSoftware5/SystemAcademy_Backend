package io.github.agilesoftware5.systemacademy.identity.infrastructure.bootstrap;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.InviteUserCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.RegisterUserCommandService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.InviteUserCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RegisterUserCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Garantiza al arrancar que existe el administrador configurado en ADMIN_EMAIL.
 * Sin ningún ADMIN y con ADMIN_PASSWORD, lo crea con esa contraseña (primer arranque, local, CI).
 * En cualquier otro caso lo invita por correo y la persona fija su propia contraseña desde el enlace.
 * Si ese correo ya existe no hace nada, así que se puede repetir sin efectos.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    static final int MIN_PASSWORD_LENGTH = 12;

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final RegisterUserCommandService registerUserCommandService;
    private final InviteUserCommandService inviteUserCommandService;
    private final String email;
    private final String password;
    private final String fullName;

    public AdminBootstrapRunner(
            UserRepository userRepository,
            RegisterUserCommandService registerUserCommandService,
            InviteUserCommandService inviteUserCommandService,
            @Value("${app.bootstrap-admin.email:}") String email,
            @Value("${app.bootstrap-admin.password:}") String password,
            @Value("${app.bootstrap-admin.full-name:Administrador}") String fullName
    ) {
        this.userRepository = userRepository;
        this.registerUserCommandService = registerUserCommandService;
        this.inviteUserCommandService = inviteUserCommandService;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || userRepository.existsByEmail(new Email(email))) {
            return;
        }
        if (!password.isBlank() && !userRepository.existsByRole(Role.ADMIN)) {
            createWithPassword();
            return;
        }
        invite();
    }

    private void createWithPassword() {
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException("ADMIN_PASSWORD debe tener al menos " + MIN_PASSWORD_LENGTH + " caracteres");
        }
        var result = registerUserCommandService.handle(new RegisterUserCommand(email, password, fullName, Role.ADMIN));
        if (result.isFailure()) {
            throw new IllegalStateException("no se pudo crear el administrador inicial: " + result.getError().message());
        }
        log.info("administrador inicial creado id={}", result.getValue().getId());
    }

    private void invite() {
        var result = inviteUserCommandService.handle(new InviteUserCommand(email, fullName, Role.ADMIN, "El equipo de Criteria"));
        if (result.isFailure()) {
            throw new IllegalStateException("no se pudo invitar al administrador: " + result.getError().message());
        }
        log.info("administrador invitado por correo id={}", result.getValue().getId());
    }
}
