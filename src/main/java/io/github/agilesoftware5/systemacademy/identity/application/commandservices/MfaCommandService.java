package io.github.agilesoftware5.systemacademy.identity.application.commandservices;

import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.DisableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.EnableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RegenerateRecoveryCodesCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.SetupMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.MfaSetup;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;

import java.util.List;

public interface MfaCommandService {

    Result<MfaSetup> setup(SetupMfaCommand command);

    /** Confirma el primer código y activa el factor. Devuelve los códigos de recuperación, que no se vuelven a mostrar. */
    Result<List<String>> enable(EnableMfaCommand command);

    Result<Void> disable(DisableMfaCommand command);

    Result<List<String>> regenerateRecoveryCodes(RegenerateRecoveryCodesCommand command);
}
