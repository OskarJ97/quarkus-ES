package com.example.resource;

import com.example.util.Validator;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Przepisany ItemHandler z Vert.x.
// Vert.x: router.route("/items*").handler(JWTAuthHandler.create(jwtAuth))
// Quarkus: @RolesAllowed("**") — wymaga ważnego JWT, nie sprawdza ról
@Path("/items")
@ApplicationScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("**")
public class ItemResource {

    @Inject
    MongoClient mongoClient;

    @ConfigProperty(name = "quarkus.mongodb.database", defaultValue = "microservice")
    String dbName;

    // Vert.x: router.post("/items").handler(itemHandler::create)
    @POST
    public Response create(@Context SecurityContext security, Map<String, String> body) {
        // Vert.x: ctx.user().principal().getString("sub")
        String userId = security.getUserPrincipal().getName();

        Validator.validateItemName(body == null ? null : body.get("name"));

        MongoCollection<Document> items = mongoClient.getDatabase(dbName).getCollection("items");

        Document item = new Document()
                .append("_id", UUID.randomUUID().toString())
                .append("owner", userId)
                .append("name", body.get("name"));

        // Vert.x: mongoClient.insert("items", item).onSuccess(id -> ctx.response().setStatusCode(204).end())
        items.insertOne(item);
        return Response.noContent().build();
    }

    // Vert.x: router.get("/items").handler(itemHandler::list)
    @GET
    public List<Map<String, String>> list(@Context SecurityContext security) {
        String userId = security.getUserPrincipal().getName();

        MongoCollection<Document> items = mongoClient.getDatabase(dbName).getCollection("items");

        // Vert.x: mongoClient.find("items", new JsonObject().put("owner", userId)).onSuccess(items -> { ... })
        List<Map<String, String>> result = new ArrayList<>();
        items.find(new Document("owner", userId))
                .forEach(doc -> result.add(Map.of(
                        "id", doc.getString("_id"),
                        "name", doc.getString("name")
                )));

        return result;
    }
}
