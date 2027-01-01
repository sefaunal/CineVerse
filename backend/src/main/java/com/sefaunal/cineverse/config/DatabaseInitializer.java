package com.sefaunal.cineverse.config;

import com.sefaunal.cineverse.user.AdminBootstrap;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

/** Creates the indexes and the first administrator before the web server accepts requests. */
@Component
class DatabaseInitializer implements SmartInitializingSingleton {

    private final DatabaseIndexes indexes;
    private final AdminBootstrap adminBootstrap;

    DatabaseInitializer(DatabaseIndexes indexes, AdminBootstrap adminBootstrap) {
        this.indexes = indexes;
        this.adminBootstrap = adminBootstrap;
    }

    @Override
    public void afterSingletonsInstantiated() {
        indexes.create();
        adminBootstrap.run();
    }
}
