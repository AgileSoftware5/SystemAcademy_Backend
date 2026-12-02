package io.github.agilesoftware5.systemacademy.submissions.infrastructure.grading;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Política de reintento hacia el servicio de IA, configurable por ambiente (BE-08b). */
@Configuration
public class AiRetryConfig {

    @Bean
    public AiCallRetry aiCallRetry(
            @Value("${grading.ai.retry.max-attempts:3}") int maxAttempts,
            @Value("${grading.ai.retry.backoff-millis:2000}") long backoffMillis,
            MeterRegistry meters
    ) {
        return new AiCallRetry(maxAttempts, backoffMillis, Thread::sleep, meters);
    }
}
