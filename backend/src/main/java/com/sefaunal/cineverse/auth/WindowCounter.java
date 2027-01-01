package com.sefaunal.cineverse.auth;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/** Anahtar başına, ilk olaydan başlayan 15 dakikalık pencerede sayım. Bellektedir; yeniden başlatınca sıfırlanır. */
class WindowCounter {

    private static final long WINDOW_NANOS = Duration.ofMinutes(15).toNanos();
    private static final int MAX_KEYS = 50_000;

    private final int limit;
    private final Function<Duration, RuntimeException> whenExceeded;
    private final Map<String, Count> counts = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Count> eldest) {
            return size() > MAX_KEYS;
        }
    };

    private record Count(long start, int value) {
    }

    WindowCounter(int limit, Function<Duration, RuntimeException> whenExceeded) {
        this.limit = limit;
        this.whenExceeded = whenExceeded;
    }

    synchronized void add(String key) {
        long now = System.nanoTime();
        Count current = counts.get(key);
        if (current == null || now - current.start() >= WINDOW_NANOS) {
            // Sona yeniden eklenir: dolunca en eski pencere atılır.
            counts.remove(key);
            counts.put(key, new Count(now, 1));
        } else if (current.value() >= limit) {
            throw whenExceeded.apply(Duration.ofNanos(WINDOW_NANOS - (now - current.start())));
        } else {
            counts.put(key, new Count(current.start(), current.value() + 1));
        }
    }

    synchronized void undo(String key) {
        counts.computeIfPresent(key, (k, current) ->
                current.value() <= 1 ? null : new Count(current.start(), current.value() - 1));
    }

    synchronized void forget(String key) {
        counts.remove(key);
    }
}
