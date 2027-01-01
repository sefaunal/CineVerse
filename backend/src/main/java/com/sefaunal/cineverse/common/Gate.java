package com.sefaunal.cineverse.common;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Ağır işlerin aynı anda en çok kaç tane çalışacağını sınırlar; sıra gelmezse 503 döner. */
public final class Gate implements AutoCloseable {

    private static final Duration RETRY_AFTER = Duration.ofSeconds(10);

    private final Semaphore permits;
    private final int maxWaiting;
    private final Duration maxWait;
    private final AtomicInteger waiting = new AtomicInteger();

    /**
     * @param maxWaiting fazlası beklemeden geri çevrilir; yoksa bekleyenler bütün istek iş parçacıklarını tutup
     *                   siteyi durdurabilir
     */
    public Gate(int permits, int maxWaiting, Duration maxWait) {
        this.permits = new Semaphore(permits, true);
        this.maxWaiting = maxWaiting;
        this.maxWait = maxWait;
    }

    /** {@code try (var turn = gate.enter())} ile kullanılır. */
    public Gate enter() {
        if (permits.tryAcquire()) {
            return this;
        }
        try {
            if (waiting.incrementAndGet() <= maxWaiting
                    && permits.tryAcquire(maxWait.toMillis(), TimeUnit.MILLISECONDS)) {
                return this;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            waiting.decrementAndGet();
        }
        throw ApiException.busy(RETRY_AFTER);
    }

    @Override
    public void close() {
        permits.release();
    }
}
