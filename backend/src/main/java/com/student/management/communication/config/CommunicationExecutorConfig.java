package com.student.management.communication.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * Dedicated, bounded pool for communication work. It is separate from {@code tenantTaskExecutor} so a large
 * broadcast can never delay login OTP emails. When it is full, work is rejected (never run on an HTTP
 * thread) and the poller simply picks the job up on its next tick.
 */
@Configuration
public class CommunicationExecutorConfig {

    @Bean(name = "communicationTaskExecutor")
    public ThreadPoolTaskExecutor communicationTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(12);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("CommWorker-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }
}
