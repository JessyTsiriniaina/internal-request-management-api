# Internal Request Management API

A production-ready REST API for managing internal requests in an organization, built with **Spring Boot 4**, **Spring Security + JWT**, **Spring Data JPA** and **PostgreSQL**.

Employees submit leave, equipment, purchase, IT-support or other requests; managers move them through a strict workflow (`PENDING → IN_PROGRESS → APPROVED | REJECTED`, plus `CANCELLED`); admins manage users and departments. Every read and write is scoped by role, ownership and department.

> Why this project exists: it demonstrates a professional backend engineering workflow — layered architecture, hand-written DTO mapping, validation, centralized error handling, JWT auth with RBAC, Flyway migrations, a Dockerized deployment, and an 85-test suite (unit + integration).

---

## Features

- **Authentication**: registration (always `EMPLOYEE`) and login
  - Signed, expiring JWT (`jjwt`, HS512, 1 hour by default)
  - BCrypt password hashing
  - Mandatory `JWT_SECRET`; the app fails fast if it is missing or invalid
- **Roles and access control**: `EMPLOYEE`, `MANAGER`, `ADMIN`
  - `@PreAuthorize` gates on controllers
  - Service-level ownership and department checks
- **Requests**: full CRUD + workflow actions (`start-progress`, `approve`, `reject`, `assign`, `cancel`)
  - Soft delete for requests and comments
  - `URGENT` requests require a justification
  - A `REJECTED` request cannot be approved directly
- **Reference data**: 5 departments and 5 request types seeded by `V7`
  - Read-only `GET /api/request-types` and `GET /api/request-types/{id}`
- **Filtering**: by `status`, `priority`, `typeId`, `createdById`, `assignedToId`, `department` (id or name), `includeDeleted`, `page`, `size` and `sort`
  - Sort properties are allowlisted per resource; invalid values return `400`
  - Page size is capped at 100; `includeDeleted=true` is `ADMIN`-only (`403` otherwise)
- **Access scope**: read/write scope is enforced in the service layer as well as by `@PreAuthorize`
  - `MANAGER` actions are department-scoped; a manager without a department is denied
  - Comments follow the same read scope as their request
- **CORS**: disabled by default; enable explicitly with `CORS_ALLOWED_ORIGINS`
- **Validation**: Bean Validation on DTOs + explicit business rules in services
- **Error handling**: uniform `ErrorResponse` JSON from focused `@RestControllerAdvice` handlers (400/401/403/404/405/409/415)
- **OpenAPI / Swagger UI**: documented endpoints, request/response schemas, bearer auth
- **Database migrations**: Flyway versioned SQL, validated at startup (`ddl-auto: validate`)
- **Tests**: 85 tests — service unit tests (Mockito) and integration tests (`MockMvc` + real JWTs against local PostgreSQL)

---

## Tech Stack

| Layer      | Technology                                                        |
|------------|-------------------------------------------------------------------|
| Language   | Java 25                                                           |
| Framework  | Spring Boot 4.1.1 (Spring MVC, Data JPA, Security, Validation)    |
| Security   | Spring Security 7.1.1 + JWT (`jjwt 0.13.0`)                       |
| Database   | PostgreSQL 18 (local or Compose service)                          |
| Migrations | Flyway 12.4.0                                                     |
| Docs       | Springdoc OpenAPI 3 / Swagger UI                                  |
| Build      | Maven (wrapper)                                                   |
| DevOps     | Docker, Docker Compose, GitHub Actions CI                         |
| Tests      | JUnit 5, Mockito, MockMvc                                         |

---

Layered packages under `io.jessytsiriniaina.internalrequestmanagement`:

```
config/          Spring MVC / OpenAPI / security configuration
controller/      REST endpoints (DTO in / DTO out)
dto/<feature>/   Request/response records + validation
entity/          JPA entities (never exposed)
enums/           UserRole, RequestStatus, RequestPriority
exception/       Domain exceptions + ErrorResponse + advice handlers
mapper/          Hand-written entity <-> DTO mapping
repository/      Spring Data JPA repositories
security/        JWT provider/filter, UserPrincipal, 401/403 handlers
service/         Business logic
specification/   Dynamic filters for requests
```

All routes are automatically prefixed with `/api` by `ApiPrefixConfig`; controllers do not hard-code `/api`.

---

## Getting Started

### Prerequisites

- Java 25 (JDK)
- Maven (or use the included `./mvnw` wrapper)
- PostgreSQL 18 (local) **or** Docker + Docker Compose
- `openssl` (recommended, to generate a JWT secret)

### 1. Clone and configure

```bash
git clone git@github.com:JessyTsiriniaina/internal-request-management-api.git
cd internal-request-management-api

cp .env.example .env
```

Edit `.env` with your own values:

```dotenv
DB_URL=jdbc:postgresql://localhost:5432/internal_request_management
DB_USERNAME=app_user
DB_PASSWORD=change-me

# base64-encoded HMAC key, at least 32 bytes (64 recommended). Generate: openssl rand -base64 48
JWT_SECRET=change-me-to-a-very-long-random-secret-key-for-hs512

JWT_EXPIRATION_MS=3600000

# Comma-separated browser origins allowed to call the API (empty = CORS disabled)
CORS_ALLOWED_ORIGINS=http://localhost:3000
```

Adjust `DB_URL` / `DB_USERNAME` to match your local PostgreSQL role. The app refuses to start without a valid `JWT_SECRET`.

### 2. Run locally

Create the database first:

```sql
CREATE DATABASE internal_request_management;
```

Then run:

```bash
./mvnw spring-boot:run
```

Flyway applies `V1`–`V7` and Hibernate validates the schema. Wait for `Started InternalRequestManagementApplication`, then open `http://localhost:8080`.

### 3. Run with Docker Compose (production profile)

```bash
docker compose up --build
```

This starts:

- `db` — PostgreSQL 18 with a persistent `postgres_data` volume mounted at `/var/lib/postgresql` and a `pg_isready` healthcheck
- `api` — multi-stage Maven/Temurin 25 build, non-root user, waiting for the database to be healthy

The API is available at `http://localhost:8080` and Swagger UI at `http://localhost:8080/swagger-ui.html`.

Stop with `docker compose down` (add `-v` to remove the data volume).

---

## Configuration

All configuration is environment-driven (never hard-coded):

| Variable              | Description                                        | Default                        |
|-----------------------|----------------------------------------------------|--------------------------------|
| `DB_URL`              | JDBC URL for PostgreSQL                            | — (required)                   |
| `DB_USERNAME`         | Database user                                      | — (required)                   |
| `DB_PASSWORD`         | Database password                                  | — (required)                   |
| `DB_NAME`             | Database name (Docker only)                        | `internal_request_management`  |
| `JWT_SECRET`          | base64-encoded HMAC key (≥ 32 bytes)               | — (required)                   |
| `JWT_EXPIRATION_MS`   | Access token lifetime in ms                        | `3600000` (1 hour)             |
| `CORS_ALLOWED_ORIGINS`| Comma-separated allowed browser origins            | empty (CORS disabled)          |
| `API_PORT`            | Host port mapped to the API container              | `8080`                         |
| `TEST_DB_URL`         | JDBC URL used by the `test` profile                 | local test DB                  |
| `TEST_DB_USERNAME`    | Test database user                                 | `DB_USERNAME` fallback         |
| `TEST_DB_PASSWORD`    | Test database password                             | `DB_PASSWORD` fallback         |

Profiles:

- **default** (`application.yaml`) — dev/prod baseline; `.env` is imported if present, Flyway enabled, Hibernate `validate`
- **test** (`application-test.yaml`) — dedicated local PostgreSQL database, Flyway `V1`–`V7`, dummy JWT secret, transactions rolled back after each test

> The project ships without default secrets. Generate a fresh production secret with `openssl rand -base64 48` and inject it as an environment variable or Docker secret — never commit it and never reuse the local `.env` value.

---

## Bootstrap the first ADMIN

Self-registration always creates an `EMPLOYEE`, and `POST /api/users` requires `ADMIN`. Migration `V7` seeds departments and request types but **no users**, so the very first ADMIN must be inserted out of band. Never put a password or hash in a Flyway migration, `Dockerfile`, `compose.yml` or Git history.

### 1. Start the app once

Boot the application (locally or with Compose) so Flyway creates the schema. The columns are `first_name` / `last_name` after `V6`; there is no `users.name` column.

### 2. Generate a BCrypt hash

Use the exact encoder the app verifies with (`BCryptPasswordEncoder(10)`). The password is typed interactively, so it never lands in shell history:

```bash
JAR=$(find ~/.m2/repository/org/springframework/security/spring-security-crypto -name 'spring-security-crypto-*.jar' | sort | tail -1)
jshell --class-path "$JAR"
```

Inside `jshell`:

```java
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
var enc = new BCryptPasswordEncoder(10);
System.out.println(enc.encode(new String(System.console().readPassword("New ADMIN password: "))));
/exit
```

Copy the printed `$2a$10$...` value. Do not use an online generator: JWT websites produce JWT material, not BCrypt hashes, and pasting a real password into any website leaks it. Treat this bootstrap password as temporary.

### 3. Load the environment and insert the row

```bash
set -a
. ./.env
set +a

DB_NAME="${DB_NAME:-internal_request_management}"
ADMIN_EMAIL='admin@example.com'
read -rs -p 'Paste the BCrypt hash: ' ADMIN_HASH
echo
```

With the Compose database:

```bash
docker compose exec -T db psql -U "$DB_USERNAME" -d "$DB_NAME" <<EOF
INSERT INTO users (first_name, last_name, email, password, role, department_id, created_at, updated_at)
VALUES ('Bootstrap', 'Admin', '$ADMIN_EMAIL', '$ADMIN_HASH', 'ADMIN', NULL, now(), now())
RETURNING id, email, role;
EOF
```

With a plain PostgreSQL instance on the host:

```bash
docker run --rm --network host -e PGPASSWORD="$DB_PASSWORD" postgres:18-alpine \
  psql -h localhost -U "$DB_USERNAME" -d "$DB_NAME" <<EOF
INSERT INTO users (first_name, last_name, email, password, role, department_id, created_at, updated_at)
VALUES ('Bootstrap', 'Admin', '$ADMIN_EMAIL', '$ADMIN_HASH', 'ADMIN', NULL, now(), now())
RETURNING id, email, role;
EOF
```

Clear the scratch variable:

```bash
unset ADMIN_HASH
```

### 4. Verify the row

```bash
docker compose exec -T db psql -U "$DB_USERNAME" -d "$DB_NAME" \
  -c "SELECT id, email, role FROM users WHERE email = '$ADMIN_EMAIL';"
```

### 5. Log in and create the real accounts

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@example.com","password":"<bootstrap-password>"}'
```

Use the returned `token` as a bearer token to create the real ADMIN(s) and MANAGER(s):

```bash
curl -X POST http://localhost:8080/api/users \
  -H "Authorization: Bearer <admin-token>" \
  -H 'Content-Type: application/json' \
  -d '{
    "firstName": "Jessy",
    "lastName": "Tsiriniaina",
    "email": "real-admin@example.com",
    "password": "strongPass123",
    "role": "ADMIN",
    "departmentId": 1
  }'
```

### 6. Rotate and clean up

The bootstrap password has been typed in a terminal and may remain in a `jshell` history file: treat it as exposed. Set a fresh password on the account, delete any throwaway verification users, and run `git status --short` to confirm that no hash or password was written to a tracked file. A local-only runbook also exists in `BOOTSTRAP_ADMIN.local.md` (gitignored).

---

## API Endpoints

Base path: `/api` (all controllers are prefixed automatically). Public routes do not require a JWT; every other route needs `Authorization: Bearer <token>`.

### Authentication

| Method | Endpoint              | Description                                      | Errors   |
|--------|-----------------------|--------------------------------------------------|----------|
| POST   | `/api/auth/register`  | Register an `EMPLOYEE` and get a token           | 400, 409 |
| POST   | `/api/auth/login`     | Login with email + password and get a token      | 400, 401 |

> **Breaking contract:** `register` has no `role` field. Sending `"role":"ADMIN"` returns `400`; use `POST /api/users` with an ADMIN token instead.

### Users

| Method | Endpoint            | Description                                             | Errors           |
|--------|---------------------|---------------------------------------------------------|------------------|
| GET    | `/api/users/me`     | Current authenticated user                              | 401              |
| GET    | `/api/users`        | List users (paginated)                                  | 401, 403         |
| GET    | `/api/users/{id}`   | Get a user (self, MANAGER or ADMIN only)                | 401, 403, 404    |
| POST   | `/api/users`        | Create a user with an explicit role                     | 400, 401, 403, 409 |
| PUT    | `/api/users/{id}`   | Update a user                                           | 400, 401, 403, 404, 409 |
| DELETE | `/api/users/{id}`   | Delete a user                                           | 401, 403, 404    |

### Departments and request types

| Method | Endpoint                                        | Description                          | Errors        |
|--------|-------------------------------------------------|--------------------------------------|---------------|
| GET    | `/api/departments`                              | List departments (public)            | —             |
| GET    | `/api/departments/{id}`                         | Get a department (public)            | 404           |
| POST   | `/api/departments`                              | Create a department                  | 400, 401, 403, 409 |
| PUT    | `/api/departments/{id}`                         | Update a department                  | 400, 401, 403, 404, 409 |
| DELETE | `/api/departments/{id}`                         | Delete a department                  | 401, 403, 404 |
| GET    | `/api/request-types`                            | List seeded request types (public)   | —             |
| GET    | `/api/request-types/{id}`                       | Get a request type (public)          | 404           |

### Requests

| Method | Endpoint                                                   | Description                                      | Errors           |
|--------|------------------------------------------------------------|--------------------------------------------------|------------------|
| POST   | `/api/requests`                                            | Create a request                                 | 400, 401, 404    |
| GET    | `/api/requests`                                            | List requests (filter + paginate)                | 400, 401, 403    |
| GET    | `/api/requests/{id}`                                       | Get one request                                  | 401, 403, 404    |
| PUT    | `/api/requests/{id}`                                       | Replace a `PENDING` request                      | 400, 401, 403, 404, 409 |
| DELETE | `/api/requests/{id}`                                       | Soft-delete a `PENDING` request                  | 401, 403, 404, 409 |
| PATCH  | `/api/requests/{id}/start-progress`                        | `PENDING` → `IN_PROGRESS` (MANAGER/ADMIN)         | 401, 403, 404, 409 |
| PATCH  | `/api/requests/{id}/approve`                               | `IN_PROGRESS` → `APPROVED` (MANAGER/ADMIN)        | 401, 403, 404, 409 |
| PATCH  | `/api/requests/{id}/reject`                                | `IN_PROGRESS` → `REJECTED`, reason required       | 400, 401, 403, 404, 409 |
| PATCH  | `/api/requests/{id}/assign`                                | Assign an assignee (MANAGER/ADMIN)               | 400, 401, 403, 404, 409 |
| PATCH  | `/api/requests/{id}/cancel`                                | `PENDING`/`IN_PROGRESS` → `CANCELLED`             | 400, 401, 403, 404, 409 |

### Comments

| Method | Endpoint                                              | Description                                  | Errors        |
|--------|-------------------------------------------------------|----------------------------------------------|---------------|
| POST   | `/api/requests/{requestId}/comments`                  | Append a comment to a request                | 400, 401, 403, 404 |
| GET    | `/api/requests/{requestId}/comments`                  | List comments for a request                  | 400, 401, 403, 404 |
| DELETE | `/api/requests/{requestId}/comments/{commentId}`      | Soft-delete a comment (author/manager/admin) | 401, 403, 404 |

`GET /api/requests` query parameters:

| Param           | Type    | Description                                                       |
|-----------------|---------|-------------------------------------------------------------------|
| `status`        | enum    | `PENDING`, `IN_PROGRESS`, `APPROVED`, `REJECTED`, `CANCELLED`      |
| `priority`      | enum    | `LOW`, `MEDIUM`, `HIGH`, `URGENT`                                 |
| `typeId`        | long    | Request type id                                                   |
| `createdById`   | long    | Creator id                                                        |
| `assignedToId`  | long    | Assignee id                                                       |
| `department`    | string  | Department id **or** name                                         |
| `includeDeleted`| boolean | Include soft-deleted requests (`ADMIN` only, else `403`)          |
| `page`          | int     | Zero-based page index                                             |
| `size`          | int     | Page size (capped at 100)                                         |
| `sort`          | string  | Allowlisted sort property, e.g. `createdAt,desc`                  |

> A numeric `department` value is interpreted as an id; any other value is matched against the department name.
> Unknown `sort` properties return `400`. Sortable request fields: `id`, `title`, `status`, `priority`, `createdAt`, `updatedAt`, `startedAt`, `approvedAt`, `rejectedAt`, `cancelledAt`.

---

## Examples

### Register

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "Ada",
    "lastName": "Lovelace",
    "email": "ada@example.com",
    "password": "strongPass123",
    "departmentId": 3
  }'
```

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresInMs": 3600000,
  "user": {
    "id": 1,
    "firstName": "Ada",
    "lastName": "Lovelace",
    "name": "Ada Lovelace",
    "email": "ada@example.com",
    "role": "EMPLOYEE",
    "department": { "id": 3, "name": "IT" },
    "createdAt": "2026-11-30T12:00:00Z",
    "updatedAt": "2026-11-30T12:00:00Z"
  }
}
```

### Login

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email": "ada@example.com", "password": "strongPass123"}'
```

### Create a request

```bash
TOKEN="<access-token>"

curl -X POST http://localhost:8080/api/requests \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "title": "New laptop",
    "description": "Need a laptop for onboarding",
    "priority": "MEDIUM",
    "typeId": 2
  }'
```

```json
{
  "id": 1,
  "title": "New laptop",
  "description": "Need a laptop for onboarding",
  "status": "PENDING",
  "priority": "MEDIUM",
  "type": { "id": 2, "name": "EQUIPMENT" },
  "createdBy": { "id": 1, "name": "Ada Lovelace", "email": "ada@example.com" },
  "assignedTo": null,
  "createdAt": "2026-11-30T12:00:00Z",
  "updatedAt": "2026-11-30T12:00:00Z",
  "deleted": false,
  "deletedAt": null,
  "rejectionReason": null,
  "cancellationReason": null,
  "startedAt": null,
  "approvedAt": null,
  "rejectedAt": null,
  "cancelledAt": null,
  "commentCount": 0,
  "comments": []
}
```

### List with filters and pagination

```bash
curl -G "http://localhost:8080/api/requests" \
  -H "Authorization: Bearer $TOKEN" \
  --data-urlencode "status=PENDING" \
  --data-urlencode "priority=HIGH" \
  --data-urlencode "department=IT" \
  --data-urlencode "page=0" \
  --data-urlencode "size=20"
```

### Move a request to `IN_PROGRESS`, then approve it

```bash
MANAGER_TOKEN="<manager-or-admin-token>"

curl -X PATCH http://localhost:8080/api/requests/1/start-progress \
  -H "Authorization: Bearer $MANAGER_TOKEN"

curl -X PATCH http://localhost:8080/api/requests/1/approve \
  -H "Authorization: Bearer $MANAGER_TOKEN"
```

---

## Error format

Every error (400, 401, 403, 404, 405, 409, 415, 500) uses the same JSON envelope:

```json
{
  "timestamp": "2026-11-30T12:00:00Z",
  "status": 404,
  "error": "NOT_FOUND",
  "message": "Request not found: 12",
  "path": "/api/requests/12"
}
```

No stack trace is returned to the client; unexpected exceptions are logged server-side as 500.

---

## Swagger / OpenAPI

Interactive documentation is available at:

- **Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON**: `http://localhost:8080/v3/api-docs`

Use the **Authorize** button to paste a bearer token and try authenticated endpoints directly. Screenshots can be taken from that UI; they are not generated automatically in this repository.

---

## Database migrations (Flyway)

Migrations live in `src/main/resources/db/migration` and run automatically at startup:

| Version | Script                                    | Content                                                              |
|---------|-------------------------------------------|----------------------------------------------------------------------|
| V1      | `V1__init.sql`                            | Initial schema: departments, request_types, users, requests, comments + indexes |
| V2      | `V2__soft_delete_requests.sql`            | Soft delete for requests                                             |
| V3      | `V3__department_name_case_insensitive.sql`| Case-insensitive uniqueness for department names                     |
| V4      | `V4__add_request_workflow_reasons.sql`    | Workflow timestamps and rejection/cancellation reasons               |
| V5      | `V5__soft_delete_request_comments.sql`    | Soft delete for comments                                             |
| V6      | `V6__split_user_name.sql`                 | `first_name` / `last_name` replace `users.name`                      |
| V7      | `V7__seed_reference_data.sql`             | 5 departments + 5 request types, idempotent, **no user rows**        |

Hibernate runs with `ddl-auto: validate`, so schema drift fails loudly at boot instead of being silently corrected.

---

## Tests

```bash
./mvnw test
```

The suite (85 tests) covers:

- **Service unit tests** (Mockito) — workflow transitions, ownership/department rules, `URGENT` justification, duplicate email/name conflicts, service-level role/department gates, delete-state guard, system-comment authorship
- **Integration tests** (`MockMvc` + real JWTs) — registration/login, request lifecycle, seeded reference data, error envelopes, `includeDeleted` scoping, sort validation, page-size cap, comment read scope, CORS preflight
- **Error handling tests** — 400 for invalid enum/JSON parameters, 404 for unknown URLs, 405 for wrong methods, 415 for unsupported media types, 401 filter-chain envelope

Integration tests use a dedicated local PostgreSQL database, created once:

```sql
CREATE DATABASE internal_request_management_test;
```

The `test` profile uses `TEST_DB_URL`, `TEST_DB_USERNAME` / `TEST_DB_PASSWORD` (falling back to `DB_*`) and a dummy JWT secret. No real secret is versioned.

---

## CI / CD

GitHub Actions (`.github/workflows/ci.yml`):

1. Triggers on push and pull requests targeting `main`
2. Sets up Temurin JDK 25 with the Maven cache
3. Starts a PostgreSQL 18 service with `internal_request_management_test`
4. Runs `./mvnw -B verify`

No Testcontainers is used: CI provides an equivalent PostgreSQL service through environment variables.

---

## Project structure

```
.
├── .github/workflows/ci.yml      # CI pipeline
├── .env.example                  # Template for environment variables
├── Dockerfile                    # Multi-stage build (Maven 3.9 / Temurin 25 -> slim JRE)
├── docker-compose.yml            # app + PostgreSQL (healthcheck, named volume)
├── LICENSE                       # MIT
├── pom.xml
├── mvnw / mvnw.cmd                # Maven wrapper
└── src/
    ├── main/
    │   ├── java/io/jessytsiriniaina/internalrequestmanagement/
    │   │   ├── config/
    │   │   ├── controller/
    │   │   ├── dto/
    │   │   ├── entity/
    │   │   ├── enums/
    │   │   ├── exception/
    │   │   ├── mapper/
    │   │   ├── repository/
    │   │   ├── security/
    │   │   ├── service/
    │   │   └── specification/
    │   └── resources/
    │       ├── application.yaml
    │       └── db/migration/V1__init.sql ... V7__seed_reference_data.sql
    └── test/
        ├── resources/application-test.yaml
        └── java/io/jessytsiriniaina/internalrequestmanagement/
```

---

## Licence

MIT — see `LICENSE`.
