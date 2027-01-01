package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.common.ApiException;
import com.sefaunal.cineverse.common.Keys;
import org.springframework.stereotype.Component;

import java.util.function.BooleanSupplier;

/**
 * Parola tahminini yavaşlatır. Anahtarda IP de bulunur ki yalnızca kullanıcı adını bilen biri başkasının girişini
 * kilitleyemesin.
 */
@Component
public class PasswordAttempts {

    private static final int MAX_FAILURES = 10;
    private static final int MAX_USERNAME = 75;

    private final WindowCounter failures = new WindowCounter(MAX_FAILURES,
            wait -> ApiException.tooMany("Çok fazla hatalı parola denemesi.", wait));

    boolean verifyLogin(String username, String ip, BooleanSupplier check) {
        String key = Keys.ofAccount(username);
        return verify("login:" + key.substring(0, Math.min(key.length(), MAX_USERNAME + 1)) + "|" + ClientNetwork.of(ip), check);
    }

    public boolean verifyOwn(String userId, BooleanSupplier check) {
        return verify("user:" + userId, check);
    }

    /** Deneme parola karşılaştırılmadan önce sayılır; yoksa eşzamanlı istekler sınırı birlikte aşardı. */
    private boolean verify(String key, BooleanSupplier check) {
        failures.add(key);
        boolean finished = false;
        try {
            boolean correct = check.getAsBoolean();
            finished = true;
            if (correct) {
                failures.forget(key);
            }
            return correct;
        } finally {
            if (!finished) {
                failures.undo(key);
            }
        }
    }
}
