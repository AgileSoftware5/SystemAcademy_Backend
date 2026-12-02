package io.github.agilesoftware5.systemacademy.submissions.infrastructure.grading;

import com.sun.net.httpserver.HttpServer;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.CriterionVerdict;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.ImprovementInput;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.QuestionGradingInput;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.RubricCriterionInput;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.GradingEngineException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** BE-08a: reintento con espera creciente ante límite del LLM (429), saturación y caídas breves. */
class AiRetryTest {

    private final UUID criterion = UUID.randomUUID();
    private final List<Long> sleeps = new ArrayList<>();
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private AiCallRetry retry(int attempts) {
        return new AiCallRetry(attempts, 100, sleeps::add, meters);
    }

    /** Servidor que responde con los estados dados, en orden, y repite el último. */
    private AtomicInteger serverRespondingWith(String path, int[] statuses, String okBody) throws IOException {
        var calls = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(path, exchange -> {
            int status = statuses[Math.min(calls.getAndIncrement(), statuses.length - 1)];
            byte[] bytes = (status == 200 ? okBody : "{}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return calls;
    }

    private String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private QuestionGradingInput gradingInput() {
        return new QuestionGradingInput(UUID.randomUUID(), "stem", "model", "respuesta",
                List.of(new RubricCriterionInput(criterion, "c")));
    }

    private String gradeBody() {
        return """
                {"generalFeedback":"ok","model":"m","criteria":[
                  {"rubricCriterionId":"%s","verdict":"MEETS","evidence":"e","feedback":"f"}]}
                """.formatted(criterion);
    }

    @Test
    void rateLimitIsRetriedWithDoublingWaitUntilItSucceeds() throws IOException {
        var calls = serverRespondingWith("/api/v1/grade", new int[]{429, 429, 200}, gradeBody());
        var engine = new HttpGradingEngine(url(), "", 5, retry(3));

        var result = engine.grade(gradingInput());

        assertEquals("m", result.model());
        assertEquals(3, calls.get());
        assertEquals(List.of(100L, 200L), sleeps);
        assertEquals(2.0, meters.counter("grading.ai.retries", "operation", "grade").count());
    }

    @Test
    void serviceUnavailableAndBadGatewayAreAlsoRetried() throws IOException {
        var calls = serverRespondingWith("/api/v1/grade", new int[]{503, 502, 200}, gradeBody());

        new HttpGradingEngine(url(), "", 5, retry(3)).grade(gradingInput());

        assertEquals(3, calls.get());
    }

    @Test
    void givesUpAfterTheConfiguredAttemptsWithTheLastMessage() throws IOException {
        var calls = serverRespondingWith("/api/v1/grade", new int[]{429}, "{}");
        var engine = new HttpGradingEngine(url(), "", 5, retry(3));

        var e = assertThrows(GradingEngineException.class, () -> engine.grade(gradingInput()));

        assertTrue(e.getMessage().contains("saturado"));
        assertEquals(3, calls.get());
        assertEquals(2, sleeps.size());
    }

    @Test
    void gatewayTimeoutAndClientErrorsAreNotRetried() throws IOException {
        var calls504 = serverRespondingWith("/api/v1/grade", new int[]{504}, "{}");
        assertThrows(GradingEngineException.class, () -> new HttpGradingEngine(url(), "", 5, retry(3)).grade(gradingInput()));
        assertEquals(1, calls504.get());
        server.stop(0);

        var calls400 = serverRespondingWith("/api/v1/grade", new int[]{400}, "{}");
        assertThrows(GradingEngineException.class, () -> new HttpGradingEngine(url(), "", 5, retry(3)).grade(gradingInput()));
        assertEquals(1, calls400.get());
        assertTrue(sleeps.isEmpty());
    }

    @Test
    void improvementEngineUsesTheSameRetryPolicy() throws IOException {
        var calls = serverRespondingWith("/api/v1/improve", new int[]{429, 200},
                "{\"improvementFeedback\":\"  repasa el tema  \",\"model\":\"m\"}");
        var engine = new HttpImprovementEngine(url(), "", 5, retry(3));

        var advice = engine.improve(new ImprovementInput("e", "m", "r", 40.0,
                List.of(new ImprovementInput.Criterion("c", CriterionVerdict.DOES_NOT_MEET, "f"))));

        assertEquals("repasa el tema", advice);
        assertEquals(2, calls.get());
    }

    @Test
    void emptyAdviceIsAnError() throws IOException {
        serverRespondingWith("/api/v1/improve", new int[]{200}, "{\"improvementFeedback\":\" \",\"model\":\"m\"}");
        var engine = new HttpImprovementEngine(url(), "", 5, retry(1));

        assertThrows(GradingEngineException.class, () -> engine.improve(new ImprovementInput("e", null, "r", 10.0,
                List.of(new ImprovementInput.Criterion("c", CriterionVerdict.DOES_NOT_MEET, "")))));
    }

    @Test
    void retryHelperStopsWhenInterrupted() {
        var interrupting = new AiCallRetry(3, 10, millis -> {
            throw new InterruptedException();
        }, meters);

        assertThrows(GradingEngineException.class, () -> interrupting.call("grade", () -> {
            throw new GradingEngineException("saturado", null, true);
        }));
        assertTrue(Thread.interrupted(), "restaura la marca de interrupción");
    }
}
