package com.example.resource;

import com.example.exception.ConflictException;
import com.example.exception.ValidationException;
import com.example.util.Validator;
import jakarta.ws.rs.NotAuthorizedException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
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

// Przepisany AuthHandler z Vert.x.
// Główne różnice:
//   - MongoClient wstrzykiwany przez CDI zamiast przekazywanego w konstruktorze
//   - Zamiast onSuccess/onFailure callbacków — synchroniczne wywołania (blokujące)
//   - Zamiast jwtAuth.generateToken(...) — io.smallrye.jwt.build.Jwt builder
//   - Zamiast ctx.response().setStatusCode(204).end() — return Response.noContent().build()
//   - Błędy rzucane jako wyjątki (łapie je AppExceptionMapper), nie ctx.fail(...)
@Path("/")
@ApplicationScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    MongoClient mongoClient;

    // Vert.x: config().getString("mongo.db_name", "microservice")
    @ConfigProperty(name = "quarkus.mongodb.database", defaultValue = "microservice")
    String dbName;

    // Vert.x: JWTAuthOptions().getJWTOptions().setExpiresInMinutes(60)
    private static final long TOKEN_EXPIRY_SECONDS = Duration.ofMinutes(60).toSeconds();

    // Vert.x: router.post("/register").handler(authHandler::register)
    @POST
    @Path("/register")
    public Response register(Map<String, String> body) {
        if (body == null) {
            throw new ValidationException("Request body is required");
        }

        String login = body.get("login");
        String password = body.get("password");

        Validator.validateLogin(login);
        Validator.validatePassword(password);

        MongoCollection<Document> users = mongoClient.getDatabase(dbName).getCollection("users");

        // Vert.x: mongoClient.findOne("users", new JsonObject().put("login", login), null).onSuccess(...)
        Document existing = users.find(new Document("login", login)).first();
        if (existing != null) {
            throw new ConflictException("Login already taken");
        }

        Document user = new Document()
                .append("_id", UUID.randomUUID().toString())
                .append("login", login)
                .append("password", hashPassword(password));

        users.insertOne(user);

        // Vert.x: ctx.response().setStatusCode(204).end()
        return Response.noContent().build();
    }

    // Vert.x: router.post("/login").handler(authHandler::login)
    @POST
    @Path("/login")
    public Response login(Map<String, String> body) {
        if (body == null) {
            throw new ValidationException("Request body is required");
        }

        String login = body.get("login");
        String password = body.get("password");

        Validator.validateLogin(login);
        Validator.validatePassword(password);

        MongoCollection<Document> users = mongoClient.getDatabase(dbName).getCollection("users");

        // Vert.x: mongoClient.findOne("users", ...).onSuccess(user -> { ... })
        Document user = users.find(new Document("login", login)).first();
        if (user == null || !hashPassword(password).equals(user.getString("password"))) {
            throw new NotAuthorizedException("Invalid credentials");
        }

        String userId = user.getString("_id");

        // Vert.x: jwtAuth.generateToken(new JsonObject().put("sub", userId).put("login", login), ...)
        String token = Jwt.issuer("microservice")
                .subject(userId)
                .claim("login", login)
                .expiresIn(TOKEN_EXPIRY_SECONDS)
                .sign();

        // Vert.x: ctx.response().putHeader("Content-Type", "application/json").end(new JsonObject().put("token", token).encode())
        return Response.ok(Map.of("token", token)).build();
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
