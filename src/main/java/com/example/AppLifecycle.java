package com.example;

import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import io.quarkus.mongodb.reactive.ReactiveMongoClient;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationScoped
public class AppLifecycle {

    private static final Logger log = LoggerFactory.getLogger(AppLifecycle.class);

    @Inject
    ReactiveMongoClient mongoClient;

    @ConfigProperty(name = "quarkus.mongodb.database", defaultValue = "microservice")
    String dbName;

    void onStart(@Observes StartupEvent event) {
        mongoClient.getDatabase(dbName)
                .getCollection("users")
                .createIndex(Indexes.ascending("login"), new IndexOptions().unique(true))
                .subscribe().with(
                        name -> log.info("Index on users.login created (or already exists)"),
                        err -> log.error("Failed to create index on users.login", err)
                );
    }
}
