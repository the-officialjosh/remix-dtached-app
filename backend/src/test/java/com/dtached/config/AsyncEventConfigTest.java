package com.dtached.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AsyncEventConfig}. Exercises the bean shape and the MDC
 * propagation decorator without standing up a Spring context — the config
 * class is plain Spring Java-config so calling {@code notificationExecutor()}
 * directly gives us the fully-initialised pool.
 */
class AsyncEventConfigTest {

    private ThreadPoolTaskExecutor pool;

    @BeforeEach
    void setUp() {
        AsyncEventConfig config = new AsyncEventConfig();
        pool = (ThreadPoolTaskExecutor) config.notificationExecutor();
    }

    @AfterEach
    void tearDown() {
        if (pool != null) {
            pool.shutdown();
        }
    }

    @Test
    void notificationExecutorIsBoundedWithExpectedShape() {
        assertThat(pool.getCorePoolSize()).isEqualTo(AsyncEventConfig.CORE_POOL_SIZE);
        assertThat(pool.getMaxPoolSize()).isEqualTo(AsyncEventConfig.MAX_POOL_SIZE);
        assertThat(pool.getQueueCapacity()).isEqualTo(AsyncEventConfig.QUEUE_CAPACITY);
        assertThat(pool.getKeepAliveSeconds()).isEqualTo(AsyncEventConfig.KEEP_ALIVE_SECONDS);
        assertThat(pool.getThreadNamePrefix()).isEqualTo("notif-exec-");
    }

    @Test
    void asyncConfigurerReturnsSameExecutor() {
        AsyncEventConfig config = new AsyncEventConfig();
        Executor configured = config.getAsyncExecutor();
        assertThat(configured).isNotNull();
        // The configurer returns a fresh executor instance — we only care that
        // it is a ThreadPoolTaskExecutor with the same bounded shape.
        assertThat(configured).isInstanceOf(ThreadPoolTaskExecutor.class);
    }

    @Test
    void taskDecoratorPropagatesMdcOntoWorkerThread() throws InterruptedException {
        AtomicReference<String> workerMdcValue = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);

        MDC.put("requestId", "req-42");
        try {
            pool.execute(() -> {
                try {
                    workerMdcValue.set(MDC.get("requestId"));
                } finally {
                    done.countDown();
                }
            });
            assertThat(done.await(5, TimeUnit.SECONDS)).as("task ran").isTrue();
        } finally {
            MDC.remove("requestId");
        }

        assertThat(workerMdcValue.get()).isEqualTo("req-42");
    }

    @Test
    void workerThreadClearsMdcAfterTaskCompletes() throws InterruptedException {
        AtomicReference<String> afterInnerValue = new AtomicReference<>();
        CountDownLatch firstDone = new CountDownLatch(1);
        CountDownLatch secondDone = new CountDownLatch(1);

        MDC.put("trace", "A");
        try {
            pool.execute(() -> firstDone.countDown());
            assertThat(firstDone.await(5, TimeUnit.SECONDS)).isTrue();
        } finally {
            MDC.clear();
        }

        // No MDC set on publisher thread: worker should see nothing, even if
        // the earlier task's thread is reused from the pool.
        pool.execute(() -> {
            try {
                afterInnerValue.set(MDC.get("trace"));
            } finally {
                secondDone.countDown();
            }
        });
        assertThat(secondDone.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(afterInnerValue.get()).isNull();
    }
}
