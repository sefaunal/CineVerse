package com.sefaunal.cineverse.common;

import org.springframework.stereotype.Component;

import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

/**
 * Film kaydı, seçtiği oyuncu/tür/dilin var olduğunu denetleyip yazarken o kayıtlar silinemez. Süreç içi kilit
 * yeterlidir, çünkü tek backend örneği çalışır; birden çok örnek için MongoDB işlemleri gerekirdi.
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
