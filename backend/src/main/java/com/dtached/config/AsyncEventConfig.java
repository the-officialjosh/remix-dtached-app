package com.dtached.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Thread pool configuration for {@code AFTER_COMMIT} domain event listeners.
 *
 * <p><b>notificationExecutor</b> — bounded pool of {@value #CORE_POOL_SIZE}
 * threads. Used by {@link org.springframework.scheduling.annotation.Async}
 * listeners that run <i>external</i> side effects (emails, push notifications,
 * webhooks) after a successful transaction commit.
 *
 * <p><b>Why bounded.</b> Unbounded pools risk SMTP / third-party API hammering
 * under load. {@link ThreadPoolExecutor.CallerRunsPolicy} degrades gracefully —
 * the calling (listener-dispatch) thread runs the task instead of dropping it.
 *
 * <p><b>Why MDC decoration.</b> {@code AFTER_COMMIT} listeners hand work off to
 * a worker thread; without a decorator, SLF4J MDC context (request id,
 * user id) is lost. The decorator copies MDC into the worker for the duration
 * of the task.
 *
 * <p>Audit listeners stay <b>synchronous</b> on the caller thread — they must
 * run inside the outer transaction so that a failed audit rolls the write back.
 *
 * @see com.dtached.shared.domain.event.DomainEvent
 */
@Configuration
@EnableAsync
@Slf4j
public class AsyncEventConfig implements AsyncConfigurer {

    /** Primary worker count for the notification pool. */
    static final int CORE_POOL_SIZE = 8;
    /** Soft ceiling — additional threads spawned under burst. */
    static final int MAX_POOL_SIZE = 16;
    /** Queue depth before extra threads spawn (and eventually caller-runs). */
    static final int QUEUE_CAPACITY = 256;
    /** Idle timeout for non-core threads (seconds). */
    static final int KEEP_ALIVE_SECONDS = 60;
    /** Graceful-shutdown budget (seconds). */
    static final int AWAIT_TERMINATION_SECONDS = 30;

    /**
     * Bounded executor dedicated to AFTER_COMMIT event listeners. Referenced by
     * {@code @Async("notificationExecutor")}.
     */
    @Bean(name = "notificationExecutor")
    public Executor notificationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(CORE_POOL_SIZE);
        executor.setMaxPoolSize(MAX_POOL_SIZE);
        executor.setQueueCapacity(QUEUE_CAPACITY);
        executor.setKeepAliveSeconds(KEEP_ALIVE_SECONDS);
        executor.setThreadNamePrefix("notif-exec-");
        executor.setTaskDecorator(mdcPropagatingTaskDecorator());
        // Back-pressure: if the queue is full, run on the caller's thread rather
        // than silently dropping the notification.
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(AWAIT_TERMINATION_SECONDS);
        executor.initialize();
        log.info("notificationExecutor configured: core={} max={} queue={} keepAlive={}s",
                CORE_POOL_SIZE, MAX_POOL_SIZE, QUEUE_CAPACITY, KEEP_ALIVE_SECONDS);
        return executor;
    }

    /**
     * Default executor for any {@code @Async} without a named qualifier. Falls
     * through to the notification executor so stray async invocations are still
     * bounded.
     */
    @Override
    public Executor getAsyncExecutor() {
        return notificationExecutor();
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) -> log.error(
                "Uncaught exception in @Async listener {}#{}: {}",
                method.getDeclaringClass().getSimpleName(),
                method.getName(),
                ex.getMessage(), ex);
    }

    /**
     * Copies the SLF4J MDC map from the publish thread onto the worker thread
     * for the duration of the task, so log lines emitted by the listener are
     * correlated with the original request.
     */
    private TaskDecorator mdcPropagatingTaskDecorator() {
        return runnable -> {
            var contextMap = org.slf4j.MDC.getCopyOfContextMap();
            return () -> {
                var previous = org.slf4j.MDC.getCopyOfContextMap();
                if (contextMap != null) {
                    org.slf4j.MDC.setContextMap(contextMap);
                } else {
                    org.slf4j.MDC.clear();
                }
                try {
                    runnable.run();
                } finally {
                    if (previous != null) {
                        org.slf4j.MDC.setContextMap(previous);
                    } else {
                        org.slf4j.MDC.clear();
                    }
                }
            };
        };
    }
}
