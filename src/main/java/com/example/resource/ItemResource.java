package com.example.resource;

import com.example.util.Validator;
import io.quarkus.mongodb.reactive.ReactiveMongoClient;
import io.smallrye.mutiny.Uni;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.bson.Document;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Path("/items")
@ApplicationScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("**")
public class ItemResource {

    @Inject
    ReactiveMongoClient mongoClient;

    @ConfigProperty(name = "quarkus.mongodb.database", defaultValue = "microservice")
    String dbName;

    @POST
    public Uni<Response> create(@Context SecurityContext security, Map<String, String> body) {
        String userId = security.getUserPrincipal().getName();

        Validator.validateItemName(body == null ? null : body.get("name"));

        var items = mongoClient.getDatabase(dbName).getCollection("items", Document.class);

        Document item = new Document()
                .append("_id", UUID.randomUUID().toString())
                .append("owner", userId)
                .append("name", body.get("name"));

        return items.insertOne(item)
                .replaceWith(Response.noContent().build());
    }

    @GET
    public Uni<List<Map<String, String>>> list(@Context SecurityContext security) {
        String userId = security.getUserPrincipal().getName();

        var items = mongoClient.getDatabase(dbName).getCollection("items", Document.class);

        return items.find(new Document("owner", userId))
                .map(doc -> Map.<String, String>of("id", doc.getString("_id"), "name", doc.getString("name")))
                .collect().asList();
    }
}
