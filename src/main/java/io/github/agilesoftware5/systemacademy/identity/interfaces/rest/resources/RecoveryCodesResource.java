package io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources;

import java.util.List;

public record RecoveryCodesResource(List<String> codes) {

    @Override
    public String toString() {
        return "RecoveryCodesResource[...]";
    }
}
