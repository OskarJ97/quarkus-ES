# Quarkus Microservice

REST API microservice built with Quarkus, MongoDB, and JWT authentication.

## Stack

- **Quarkus 3.11** — REST (JAX-RS), CDI, dev mode with hot reload
- **MongoDB** — persistence via `quarkus-mongodb-client`
- **JWT (HS256)** — authorization via `quarkus-smallrye-jwt`

## Data model

**users** collection
| field    | type   |
|----------|--------|
| `_id`    | UUID   |
| `login`  | string |
| `password` | SHA-256 hash (Base64) |

**items** collection
| field   | type          |
|---------|---------------|
| `_id`   | UUID          |
| `owner` | UUID (user id)|
| `name`  | string        |

## Endpoints

| Method | Path        | Auth | Description                  |
|--------|-------------|------|------------------------------|
| POST   | `/register` | No   | Create account               |
| POST   | `/login`    | No   | Authenticate, returns JWT    |
| POST   | `/items`    | Yes  | Create item for current user |
| GET    | `/items`    | Yes  | List items of current user   |

Authorization header format: `Authorization: Bearer <token>`

## Running

### 1. Start MongoDB

```bash
docker-compose up -d
```

### 2. Run the app (dev mode)

```bash
mvn quarkus:dev
```

Server starts on `http://localhost:3000`.

Dev UI available at `http://localhost:3000/q/dev`.

### Running from IntelliJ

`Run → Edit Configurations → + → Maven`

| Field           | Value        |
|-----------------|--------------|
| Command line    | `quarkus:dev` |
| Working dir     | project root |

## Configuration

All config lives in `src/main/resources/application.properties`.

| Key                              | Default                     |
|----------------------------------|-----------------------------|
| `quarkus.http.port`              | `3000`                      |
| `quarkus.mongodb.connection-string` | `mongodb://localhost:27017` |
| `quarkus.mongodb.database`       | `microservice`              |

JWT key is stored in `src/main/resources/jwt-secret.jwk` (excluded from git).
To generate a new key:
```bash
echo '{"kty":"oct","k":"'$(openssl rand -base64 32 | tr -d '\n')'"}' > src/main/resources/jwt-secret.jwk
```

## Example requests

```bash
# Register
curl -X POST http://localhost:3000/register \
  -H "Content-Type: application/json" \
  -d '{"login":"user@example.com","password":"Secret123"}'

# Login
curl -X POST http://localhost:3000/login \
  -H "Content-Type: application/json" \
  -d '{"login":"user@example.com","password":"Secret123"}'
# => {"token":"eyJ..."}

# Create item
curl -X POST http://localhost:3000/items \
  -H "Authorization: Bearer eyJ..." \
  -H "Content-Type: application/json" \
  -d '{"name":"My item"}'

# List items
curl http://localhost:3000/items \
  -H "Authorization: Bearer eyJ..."
# => [{"id":"...","name":"My item"}]
```

## TODO

- [ ] Zastąpić SHA-256 algorytmem BCrypt (odporny na rainbow tables, wbudowana sól)
- [ ] Dodać HTTPS — HTTP przesyła hasło plaintextem przez sieć
- [X] Nie zwracać `err.getMessage()` klientowi w błędach 500 — generyczny komunikat, szczegóły tylko w logach
- [X] Wymagać JWT secret z konfiguracji zamiast mieć hardcoded default — fail fast przy starcie jeśli brak
- [X] Dodać indeks unikalny na polu `login` w kolekcji `users`
- [X] Walidacja inputu — minimalna długość hasła, limit rozmiaru pól, format loginu
