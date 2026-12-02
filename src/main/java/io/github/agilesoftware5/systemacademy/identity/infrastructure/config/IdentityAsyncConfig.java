package io.github.agilesoftware5.systemacademy.identity.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
public class IdentityAsyncConfig {

    private static final Logger log = LoggerFactory.getLogger(IdentityAsyncConfig.class);

    /** La recuperación de contraseña se atiende fuera de la petición para que la respuesta tarde lo mismo exista o no la cuenta. */
    @Bean(name = "credentialRequestsExecutor")
    public Executor credentialRequestsExecutor() {
        var executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("credential-requests-");
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(100);
        executor.setRejectedExecutionHandler((task, pool) -> log.warn("cola de recuperación de contraseña llena: solicitud descartada"));
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(15);
        executor.initialize();
        return executor;
    }
}
