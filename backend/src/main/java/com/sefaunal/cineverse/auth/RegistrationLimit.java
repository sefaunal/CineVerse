package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.common.ApiException;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/** Keeps one network from creating hundreds of accounts in a short time; only successful registrations count. */
@Component
class RegistrationLimit {

    private static final int MAX_ACCOUNTS = 20;

    private final WindowCounter accounts = new WindowCounter(MAX_ACCOUNTS,
            wait -> ApiException.tooMany("error.registration.limit", wait));

    <T> T register(String ip, Supplier<T> registration) {
        String network = ClientNetwork.of(ip);
        accounts.add(network);
        try {
            return registration.get();
        } catch (RuntimeException e) {
            accounts.undo(network);
            throw e;
        }
    }
}
