# FridgeManager

FridgeManager helps a household keep track of what is in its fridge: items with quantities and expiration dates,
shared grocery lists, and a history of who changed what. Several people can share one fridge.

This repository contains the Spring Boot backend (`src/`) and a React frontend (`frontend/`).

> **Status:** the backend API was reworked and versioned as `/api/v1`. The frontend still calls the previous,
> unversioned routes and has to be updated before the two work together again.

## Tech stack

- Java 25, Spring Boot 4 (Web MVC, Security, Data JPA, Validation, Actuator)
- PostgreSQL, schema managed by Flyway
- JWT access tokens (jjwt) with server-side refresh tokens
- JaVers for the change history of items and grocery lists
- MapStruct and Lombok
- JUnit 5, Mockito, Testcontainers
- React (frontend)

## Run it locally

You need Docker. Nothing else has to be installed to run the backend.

```bash
cp .env.example .env
# edit .env: choose DB_PASSWORD and set JWT_SECRET to the output of: openssl rand -base64 48
docker compose up --build
```

The API is then at `http://localhost:8080`, the API documentation at `http://localhost:8080/swagger-ui.html`,
and the health check at `http://localhost:8080/actuator/health`.

To run the backend from your IDE instead, start only the database with `docker compose up db`, export the
variables from `.env`, and start the application with the `dev` profile:

```bash
set -a && source .env && set +a
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
```

## Tests

```bash
./mvnw verify
```

This compiles the code, checks formatting, and runs the unit tests and the integration tests. The integration
tests start a real PostgreSQL in Docker (Testcontainers) and apply the Flyway migrations to it, so Docker has to
be running. The coverage report is written to `target/site/jacoco/index.html`.

Other useful commands:

| Command | What it does |
| --- | --- |
| `./mvnw spotless:apply` | Reformats the code |
| `./mvnw -Pdependency-check verify -DskipTests` | Scans dependencies for known vulnerabilities (set `NVD_API_KEY`) |

## Configuration

Every environment-specific value comes from an environment variable. The application refuses to start when a
required one is missing.

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `DB_URL` | yes | | JDBC URL, for example `jdbc:postgresql://localhost:5434/fridgedb` |
| `DB_USERNAME` | yes | | Database user |
| `DB_PASSWORD` | yes | | Database password |
| `JWT_SECRET` | yes | | Base64-encoded HMAC key, at least 256 bits (`openssl rand -base64 48`) |
| `SPRING_PROFILES_ACTIVE` | no | none | `dev` for local work, `prod` for production (JSON logs, no API docs) |
| `FRONTEND_URL` | no | `http://localhost:3000` | Allowed browser origins, comma-separated |
| `JWT_ISSUER` | no | `smartfridge` | Issuer written into and required on every access token |
| `ACCESS_TOKEN_TTL` | no | `15m` | Lifetime of an access token |
| `REFRESH_TOKEN_TTL` | no | `14d` | Lifetime of a refresh token |
| `AUTH_RATE_LIMIT` | no | `10` | Login, register and refresh attempts per window |
| `AUTH_RATE_LIMIT_WINDOW` | no | `1m` | Length of the rate-limit window |
| `INVITE_TTL` | no | `7d` | How long an invitation can be accepted |
| `DEFAULT_FRIDGE_TIME_ZONE` | no | `Europe/Vilnius` | Time zone of a new fridge unless its owner picks one |
| `EXPIRING_SOON_DAYS` | no | `3` | An item is "expiring soon" within this many days |
| `MAX_PAGE_SIZE` | no | `100` | Largest page a list endpoint returns |
| `MAX_REQUEST_SIZE` | no | `256KB` | Largest accepted request body |
| `DB_POOL_SIZE` | no | `10` | Maximum database connections |
| `API_DOCS_ENABLED` | no | `true` (`false` in `prod`) | Serves `/v3/api-docs` and Swagger UI |

## API overview

All routes are under `/api/v1`. The generated reference with every request and response shape is at
`/swagger-ui.html` (JSON at `/v3/api-docs`).

| Area | Routes |
| --- | --- |
| Authentication | `POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout` |
| Account | `GET /users/me`, `PUT /users/me/password` |
| Fridge | `GET`, `POST`, `PATCH`, `DELETE /fridge`; `GET /fridge/members`; `PUT /fridge/owner` (transfer ownership); `DELETE /fridge/members/me` (leave); `GET /fridge/activity` |
| Fridge items | `GET`, `POST /fridge/items`; `GET`, `PUT`, `DELETE /fridge/items/{id}`; `POST /fridge/items/{id}/consume`, `/restock`; `GET /fridge/items/{id}/history` |
| Invitations | `POST /fridge/invites` (owner invites); `GET /invites` (mine); `POST /invites/{id}/accept` |
| Grocery lists | `GET`, `POST /grocery-lists`; `GET`, `PUT`, `DELETE /grocery-lists/{listId}`; `GET /grocery-lists/{listId}/history`; `POST /grocery-lists/{listId}/move-to-fridge` |
| Grocery items | `GET`, `POST /grocery-lists/{listId}/items`; `PUT`, `PATCH`, `DELETE /grocery-lists/{listId}/items/{itemId}`; `GET .../history` |

Conventions:

- **Errors** are RFC 9457 problem documents (`application/problem+json`). Validation failures add an `errors`
  object that maps each invalid field to its message.
- **Lists** are paged with `page`, `size` (capped at 100) and `sort`. Only named fields can be sorted on.
  Fridge items can be filtered with `category`, `name`, `expiresBefore` and `expiresAfter`.
- **Updates** with `PUT` replace the whole resource and must send the `version` that was last read. A stale
  version returns 409. `PATCH` changes only the fields it sends.
- **Dates** are ISO 8601. Timestamps are UTC.
- Every response has an `X-Request-Id` header that also appears on the request's log lines.

### Example requests

```bash
API=http://localhost:8080/api/v1

# Register (returns accessToken and refreshToken)
curl -s -X POST $API/auth/register -H 'Content-Type: application/json' \
  -d '{"username":"alice","email":"alice@example.com","password":"correct-horse-battery"}'

TOKEN=<accessToken from the response>

# Create a fridge; timeZone is optional
curl -s -X POST $API/fridge -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"Home","timeZone":"Europe/Vilnius"}'

# Add an item
curl -s -X POST $API/fridge/items -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"Milk","quantity":2,"category":"Dairy","price":1.49,"expirationDate":"2026-12-01"}'

# List dairy items that expire by the end of November, soonest first
curl -s "$API/fridge/items?category=dairy&expiresBefore=2026-11-30&sort=expirationDate,asc" \
  -H "Authorization: Bearer $TOKEN"

# Use one unit of item 1; the item is removed when the last unit is used
curl -s -X POST $API/fridge/items/1/consume -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"amount":1}'

# Get a new token pair when the access token has expired
curl -s -X POST $API/auth/refresh -H 'Content-Type: application/json' \
  -d '{"refreshToken":"<refreshToken>"}'
```

## Design decisions

### Authentication

- The API is stateless. A client sends a short-lived JWT access token (15 minutes) in the `Authorization`
  header. There are no cookies or server sessions, which is why CSRF protection is switched off.
- Sessions continue through refresh tokens. They are random values, stored only as a SHA-256 hash, valid for 14
  days and replaced on every use. Presenting a refresh token that was already used ends every session of that
  user, because it means the token leaked.
- Changing the password ends all sessions: refresh tokens are revoked and existing access tokens stop working
  immediately, through a per-user token version carried in the token.
- Passwords are hashed with BCrypt. Login errors never say whether the username exists.
- Login, registration and refresh are rate limited per client address, and login also per username.

### Household isolation

- A user belongs to at most one fridge, and every fridge-owned record (items, grocery lists and their items,
  invitations, activity) references that fridge.
- The fridge is always taken from the authenticated user as stored in the database, on every request. Nothing in
  a request body, path or header can select another household, and a member who leaves loses access with their
  very next request.
- A resource of another household is reported as 404, exactly like one that does not exist. 403 is only used
  inside a household, for actions reserved for the owner or for the creator of a grocery list.
- Integration tests call every resource endpoint as a member of another household and as a user without one.

### Roles

- The user who creates a fridge is its owner. Only the owner can invite people, change the fridge's name and
  time zone, or delete the fridge.
- A fridge always has exactly one owner. The owner cannot leave, but can hand the fridge over to another member
  (`PUT /fridge/owner`), after which they are an ordinary member and can leave.
- Deleting the fridge removes all of its data, including its change history, and frees its members.
- Any member can add and change fridge items and add grocery lists. A grocery list and its items can be changed
  or deleted by the list's creator and by the fridge owner; every member can add items to it and mark them
  purchased.
- Invitations are addressed to one user by username, expire after 7 days and work once.

### Items and quantities

- Quantities are whole numbers greater than zero. An item whose last unit is consumed is removed from the
  fridge; its history stays visible in the activity log.
- `consume` and `restock` lock the item while they run, so two people cannot both take the last unit. Consuming
  more than is in stock is rejected with 409.
- Adding the same product twice creates two separate items. This is deliberate: two cartons of milk can have
  different expiration dates.
- Prices are exact decimals with two fraction digits.
- Categories are free text. There are no units of measure.
- A grocery list's name is unique within its household, ignoring letter case. Different households can use the
  same name.

### Dates and time zones

- Each fridge has a time zone, chosen by its owner (default `Europe/Vilnius`). "Today" for that fridge is the
  date in that zone, not the server's. It decides whether an item is `EXPIRED`, `EXPIRING_SOON` or `FRESH`, and
  whether a purchase date lies in the future.
- All date logic reads the application `Clock`, so tests run against a fixed date.

### Persistence

- Flyway owns the schema (`src/main/resources/db/migration`); Hibernate only validates it. Constraints such as
  `NOT NULL`, positive quantities and "expiry not before purchase" are enforced in the database as well as in
  code.
- JaVers creates and manages its own `jv_*` tables for the change history.
- Edits use optimistic locking: an update based on an outdated copy returns 409 instead of overwriting.

## Known limitations

- The frontend has not been updated to the `/api/v1` routes and the new request and response shapes.
- A user can belong to only one fridge.
- The owner cannot remove another member; a member can only leave on their own.
- There is no email: invitations are only visible in the app, and there is no password reset or email
  verification.
- Rate-limit counters are kept in memory per instance. With several instances the effective limit is multiplied
  by their number. Behind a reverse proxy, the proxy has to pass the real client address.
- There are no expiry notifications.
- Metrics (`/actuator/prometheus`) require an access token of a user with the `ADMIN` role, and the API has no
  way to grant that role; it is set directly in the database.

## Data model

```mermaid
erDiagram
    APP_USER }o--o| FRIDGES : "is member of"
    FRIDGES }o--|| APP_USER : "is owned by"
    FRIDGES ||--o{ ITEM_RECORD : contains
    FRIDGES ||--o{ GROCERY_LIST : has
    GROCERY_LIST ||--o{ GROCERY_ITEM : lists
    GROCERY_LIST }o--|| APP_USER : "created by"
    FRIDGES ||--o{ FRIDGE_INVITES : "invites to"
    FRIDGE_INVITES }o--|| APP_USER : "sent by"
    FRIDGE_INVITES }o--|| APP_USER : "addressed to"
    FRIDGES ||--o{ FRIDGE_USER_LOG : records
    FRIDGE_USER_LOG }o--|| APP_USER : "acted by"
    APP_USER ||--o{ REFRESH_TOKEN : holds

    APP_USER {
        bigint user_id PK
        varchar username UK
        varchar email UK
        varchar password "BCrypt hash"
        varchar role "USER or ADMIN"
        int token_version
        bigint fridge_id FK
    }
    FRIDGES {
        bigint fridge_id PK
        varchar name
        varchar time_zone
        bigint owner_id FK
        bigint version
    }
    ITEM_RECORD {
        bigint id PK
        varchar name
        int quantity "greater than 0"
        varchar category
        numeric price
        date expiration_date
        date buying_date
        bigint fridge_id FK
        bigint version
    }
    GROCERY_LIST {
        bigint id PK
        varchar name
        bigint fridge_id FK
        bigint user_id FK
        bigint version
    }
    GROCERY_ITEM {
        bigint id PK
        varchar name
        int quantity
        boolean purchased
        bigint grocery_list_id FK
        bigint version
    }
    FRIDGE_INVITES {
        bigint id PK
        varchar status "INVITED, ACCEPTED, REJECTED, EXPIRED"
        timestamptz expires_at
        bigint fridge_id FK
        bigint user_id FK
        bigint invited_user_id FK
    }
    FRIDGE_USER_LOG {
        bigint id PK
        varchar action
        jsonb details
        timestamptz timestamp
        bigint fridge_id FK
        bigint user_id FK
    }
    REFRESH_TOKEN {
        bigint id PK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz revoked_at
        bigint user_id FK
    }
```

The code is organised by layer: `controllers` call `services`, which call `repositories`. `dtos` and `mappers`
sit between the web layer and the `entities`.
