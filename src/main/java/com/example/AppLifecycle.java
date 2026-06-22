package com.example;

import com.mongodb.client.MongoClient;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// MainVerticle zastąpiony przez Quarkus bootstrap.
// Quarkus sam startuje HTTP server (port w application.properties).
// Mongo jest wstrzykiwany przez CDI (@Inject MongoClient) — nie trzeba go tworzyć ręcznie.
// JWT konfigurowany przez application.properties, nie przez kod.
@ApplicationScoped
public class AppLifecycle {

    private static final Logger log = LoggerFactory.getLogger(AppLifecycle.class);

    @Inject
    MongoClient mongoClient;

    @ConfigProperty(name = "quarkus.mongodb.database", defaultValue = "microservice")
    String dbName;

    void onStart(@Observes StartupEvent event) {
        // Vert.x: mongoClient.createIndexWithOptions("users", new JsonObject().put("login", 1), new IndexOptions().unique(true))
        mongoClient.getDatabase(dbName)
                .getCollection("users")
                .createIndex(Indexes.ascending("login"), new IndexOptions().unique(true));

        log.info("Index on users.login created (or already exists)");
    }
}
