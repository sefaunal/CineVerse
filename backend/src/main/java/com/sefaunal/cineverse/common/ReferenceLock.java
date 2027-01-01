package com.sefaunal.cineverse.common;

import org.springframework.stereotype.Component;

import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

/**
 * While a movie checks that its actors, genres and languages exist and is then written, none of those can be deleted.
 * An in-process lock is enough because a single backend instance runs; several would need MongoDB transactions.
 */
@Component
public class ReferenceLock {

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock(true);

    public <T> T whileReferencing(Supplier<T> save) {
        lock.readLock().lock();
        try {
            return save.get();
        } finally {
            lock.readLock().unlock();
        }
    }

    public <T> T whileDeleting(Supplier<T> delete) {
        lock.writeLock().lock();
        try {
            return delete.get();
        } finally {
            lock.writeLock().unlock();
        }
    }
}
