package com.sefaunal.cineverse.common;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/** Ağır işlerin aynı anda en çok kaç tane çalışacağını sınırlar; sıra gelmezse 503 döner. */
public final class Gate implements AutoCloseable {

    private static final Duration RETRY_AFTER = Duration.ofSeconds(10);

    private final Semaphore permits;
    private final Duration maxWait;

    public Gate(int permits, Duration maxWait) {
        this.permits = new Semaphore(permits, true);
        this.maxWait = maxWait;
    }

    /** {@code try (var turn = gate.enter())} ile kullanılır. */
    public Gate enter() {
        try {
            if (permits.tryAcquire(maxWait.toMillis(), TimeUnit.MILLISECONDS)) {
                return this;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw ApiException.busy(RETRY_AFTER);
    }

    @Override
    public void close() {
        permits.release();
    }
}
