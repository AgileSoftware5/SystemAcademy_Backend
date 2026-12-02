package io.github.agilesoftware5.systemacademy.shared.infrastructure;

import io.github.agilesoftware5.systemacademy.shared.infrastructure.botcheck.BotProtectionProperties;
import io.github.agilesoftware5.systemacademy.shared.infrastructure.botcheck.BotProtectionProperties.Mode;
import io.github.agilesoftware5.systemacademy.shared.infrastructure.botcheck.TurnstileBotCheck;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TurnstileBotCheckTest {

    private static final String URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    private TurnstileBotCheck check(String hostname) {
        return new TurnstileBotCheck(builder.build(), new BotProtectionProperties(Mode.TURNSTILE, "secreto", hostname, 5));
    }

    @Test
    void aValidTokenPassesAndSendsTheSecretTokenAndIp() {
        server.expect(requestTo(URL)).andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(java.util.Map.of("secret", "secreto", "response", "tok", "remoteip", "10.0.0.1")))
                .andRespond(withSuccess("{\"success\":true,\"hostname\":\"criteria.angelanampa.dev\"}", MediaType.APPLICATION_JSON));

        assertThat(check("criteria.angelanampa.dev").passes("tok", "10.0.0.1")).isTrue();
        server.verify();
    }

    @Test
    void aRejectedTokenFails() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"success\":false,\"error-codes\":[\"timeout-or-duplicate\"]}", MediaType.APPLICATION_JSON));

        assertThat(check(null).passes("tok", "10.0.0.1")).isFalse();
    }

    @Test
    void aTokenIssuedForAnotherHostnameFails() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"success\":true,\"hostname\":\"otro-sitio.com\"}", MediaType.APPLICATION_JSON));

        assertThat(check("criteria.angelanampa.dev").passes("tok", "10.0.0.1")).isFalse();
    }

    @Test
    void withoutAnExpectedHostnameAnySuccessfulTokenPasses() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"success\":true,\"hostname\":\"example.com\"}", MediaType.APPLICATION_JSON));

        assertThat(check(null).passes("tok", null)).isTrue();
    }

    @Test
    void aMissingOrOversizedTokenNeverCallsCloudflare() {
        var check = check(null);

        assertThat(check.passes(null, "10.0.0.1")).isFalse();
        assertThat(check.passes(" ", "10.0.0.1")).isFalse();
        assertThat(check.passes("x".repeat(2049), "10.0.0.1")).isFalse();
        server.verify();
    }

    @Test
    void failsClosedWhenCloudflareIsUnavailable() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(check(null).passes("tok", "10.0.0.1")).isFalse();
    }

    @Test
    void turnstileModeRequiresASecret() {
        assertThatThrownBy(() -> new BotProtectionProperties(Mode.TURNSTILE, " ", null, 5)).isInstanceOf(IllegalStateException.class);
        assertThat(new BotProtectionProperties(Mode.OFF, null, null, 5).mode()).isEqualTo(Mode.OFF);
    }
}
