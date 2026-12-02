package io.github.agilesoftware5.systemacademy.shared.infrastructure.botcheck;

import io.github.agilesoftware5.systemacademy.shared.application.botcheck.BotCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

public class TurnstileBotCheck implements BotCheck {

    static final String SITEVERIFY = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
    private static final int MAX_TOKEN_LENGTH = 2048;
    private static final Logger log = LoggerFactory.getLogger(TurnstileBotCheck.class);

    private final RestClient client;
    private final String secret;
    private final String expectedHostname;

    public TurnstileBotCheck(RestClient client, BotProtectionProperties properties) {
        this.client = client;
        this.secret = properties.secret();
        this.expectedHostname = properties.expectedHostname();
    }

    public static TurnstileBotCheck create(BotProtectionProperties properties) {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(properties.timeoutSeconds())).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(properties.timeoutSeconds()));
        return new TurnstileBotCheck(RestClient.builder().requestFactory(factory).build(), properties);
    }

    @Override
    public boolean passes(String token, String clientIp) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
            return false;
        }
        var form = new LinkedMultiValueMap<String, String>();
        form.add("secret", secret);
        form.add("response", token);
        if (clientIp != null && !clientIp.isBlank()) {
            form.add("remoteip", clientIp);
        }
        try {
            Map<?, ?> body = client.post().uri(SITEVERIFY).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Map.class);
            if (body == null || !Boolean.TRUE.equals(body.get("success"))) {
                log.info("Turnstile rechazó el token errores={}", body == null ? null : body.get("error-codes"));
                return false;
            }
            if (expectedHostname != null && !expectedHostname.isBlank() && !expectedHostname.equalsIgnoreCase(String.valueOf(body.get("hostname")))) {
                log.warn("Turnstile: el token se emitió para otro dominio hostname={}", body.get("hostname"));
                return false;
            }
            return true;
        } catch (RuntimeException ex) {
            log.warn("no se pudo consultar Turnstile; se rechaza por seguridad", ex);
            return false;
        }
    }
}
