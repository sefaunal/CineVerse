package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.Keys;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Parola tahminini yavaşlatır. Sayaç bellektedir; yeniden başlatınca sıfırlanır. Anahtarda IP de bulunur ki
 * yalnızca kullanıcı adını bilen biri başkasının girişini kilitleyemesin.
 */
@Component
public class PasswordAttempts {

    private static final int MAX_FAILURES = 10;
    private static final long WINDOW_NANOS = Duration.ofMinutes(15).toNanos();
    private static final int MAX_KEYS = 50_000;
    private static final int MAX_USERNAME = 75;

    private final Map<String, Attempts> attempts = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) {
            return size() > MAX_KEYS;
        }
    };

    private record Attempts(long start, int count) {
    }

    boolean verifyLogin(String username, String ip, BooleanSupplier check) {
        String key = Keys.ofAccount(username);
        return verify("login:" + key.substring(0, Math.min(key.length(), MAX_USERNAME + 1)) + "|" + ip, check);
    }

    public boolean verifyOwn(String userId, BooleanSupplier check) {
        return verify("user:" + userId, check);
    }

    /** Deneme parola karşılaştırılmadan önce sayılır; yoksa eşzamanlı istekler sınırı birlikte aşardı. */
    private boolean verify(String key, BooleanSupplier check) {
        count(key);
        boolean finished = false;
        try {
            boolean correct = check.getAsBoolean();
            finished = true;
            if (correct) {
                forget(key);
            }
            return correct;
        } finally {
            if (!finished) {
                uncount(key);
            }
        }
    }

    private synchronized void count(String key) {
        long now = System.nanoTime();
        Attempts current = attempts.get(key);
        if (current == null || now - current.start() >= WINDOW_NANOS) {
            // Sona yeniden eklenir: dolunca en eski pencere atılır.
            attempts.remove(key);
            attempts.put(key, new Attempts(now, 1));
        } else if (current.count() >= MAX_FAILURES) {
            throw ApiException.tooManyAttempts(Duration.ofNanos(WINDOW_NANOS - (now - current.start())));
        } else {
            attempts.put(key, new Attempts(current.start(), current.count() + 1));
        }
    }

    private synchronized void uncount(String key) {
        attempts.computeIfPresent(key, (k, current) ->
                current.count() <= 1 ? null : new Attempts(current.start(), current.count() - 1));
    }

    private synchronized void forget(String key) {
        attempts.remove(key);
    }
}
