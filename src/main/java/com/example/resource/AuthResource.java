package com.example.resource;

import com.example.exception.ConflictException;
import com.example.exception.ValidationException;
import com.example.util.Validator;
import io.quarkus.mongodb.reactive.ReactiveMongoClient;
import io.smallrye.jwt.build.Jwt;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.bson.Document;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

@Path("/")
@ApplicationScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    ReactiveMongoClient mongoClient;

    @ConfigProperty(name = "quarkus.mongodb.database", defaultValue = "microservice")
    String dbName;

    private static final long TOKEN_EXPIRY_SECONDS = Duration.ofMinutes(60).toSeconds();

    @POST
    @Path("/register")
    public Uni<Response> register(Map<String, String> body) {
        if (body == null) {
            throw new ValidationException("Request body is required");
        }

        String login = body.get("login");
        String password = body.get("password");

        Validator.validateLogin(login);
        Validator.validatePassword(password);

        var users = mongoClient.getDatabase(dbName).getCollection("users", Document.class);

        return users.find(new Document("login", login)).toUni()
                .onItem().ifNotNull().failWith(new ConflictException("Login already taken"))
                .replaceWith(new Document()
                        .append("_id", UUID.randomUUID().toString())
                        .append("login", login)
                        .append("password", hashPassword(password)))
                .flatMap(user -> users.insertOne(user).replaceWithVoid())
                .replaceWith(Response.noContent().build());
    }

    @POST
    @Path("/login")
    public Uni<Response> login(Map<String, String> body) {
        if (body == null) {
            throw new ValidationException("Request body is required");
        }

        String login = body.get("login");
        String password = body.get("password");

        Validator.validateLogin(login);
        Validator.validatePassword(password);

        var users = mongoClient.getDatabase(dbName).getCollection("users", Document.class);

        return users.find(new Document("login", login)).toUni()
                .onItem().ifNull().failWith(new NotAuthorizedException("Invalid credentials"))
                .onItem().ifNotNull().transformToUni(user -> {
                    if (!hashPassword(password).equals(user.getString("password"))) {
                        return Uni.createFrom().failure(new NotAuthorizedException("Invalid credentials"));
                    }

                    String token = Jwt.issuer("microservice")
                            .subject(user.getString("_id"))
                            .claim("login", login)
                            .expiresIn(TOKEN_EXPIRY_SECONDS)
                            .sign();

                    return Uni.createFrom().item(Response.ok(Map.of("token", token)).build());
                });
    }

    private String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(password.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
