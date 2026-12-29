# Digital Visitor Logbook

A Java 17 / Spring Boot application for visitor registration, host approval, and secure check-in/check-out. It provides server-rendered Spring MVC pages and a versioned REST API backed by MySQL and Spring JDBC.

## Features

- Visitor self-registration and visit requests
- Host-owned approval/rejection workflow
- Security check-in/check-out with duration tracking
- Admin user management and filtered CSV report export
- MVC screens and `/api/v1` endpoints sharing one authenticated session
- Role-based authorization, CSRF protection, session ID rotation, BCrypt passwords, and account/role revalidation for active sessions
- Flyway schema migrations and bounded REST list results

## Technology and architecture

- Java 17, Spring Boot 3.5, Spring MVC, Thymeleaf
- Spring Security with server-side sessions; visitor/host/security/admin roles
- Spring JDBC (`JdbcTemplate`) as the only persistence layer
- MySQL 8.4, Flyway migrations, HikariCP connection pooling
- Layering: controllers/API DTOs → services/workflow rules → DAO interfaces/JDBC implementations → MySQL
- Factory creates role-specific accounts; Observer broadcasts workflow events to notification observers (currently logged, not delivered by email/SMS)

The unused, conflicting JPA model/repositories and raw `DriverManager` connection singleton were removed. The previous “PDF” and “Excel” report classes returned text/TSV with incorrect MIME types; only the real CSV export is now advertised. CSV cells are quoted and formula-prefixed values are neutralized for spreadsheet safety.

## Local setup

Prerequisites: JDK 17+, Maven 3.8+, and Docker with Compose.

1. Copy `.env.example` to `.env`. Replace all sample values with unique local secrets; never use those values in a shared or production environment.
2. Start the app and MySQL:

   ```powershell
   docker compose up --build
   ```

   The database is bound to `127.0.0.1`; Compose persists its data in a named volume.
3. Open `http://localhost:8080`. The first startup creates an administrator from `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD`. Later startups leave the existing account unchanged. Create host and security accounts from the admin UI.

To run the application directly instead of in Compose, start MySQL and set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `BOOTSTRAP_ADMIN_EMAIL`, and `BOOTSTRAP_ADMIN_PASSWORD` in the process environment, then run:

```powershell
mvn spring-boot:run
```

Set `THYMELEAF_CACHE=false` for local template changes. Use `SESSION_COOKIE_SECURE=true` behind HTTPS. Configure the production `DB_URL` to use the database provider's verified TLS mode and supply secrets through the deployment platform, not a committed `.env`.

## Database migrations and existing installations

Flyway applies `src/main/resources/db/migration` on startup. A new database is created from the versioned schema. Existing non-empty databases are baselined at version 0 so the initial idempotent table creation runs before the integrity constraints are applied. Back up existing data before deploying. Migration V2 requires valid user roles, visit statuses, and host references; resolve invalid or orphaned legacy rows before upgrade if Flyway reports a constraint failure.

Legacy unprefixed plaintext passwords from the earlier demo schema are converted to BCrypt at startup. The four known demo accounts (`admin@test.com`, `host@test.com`, `security@test.com`, and `visitor@test.com`) are deactivated so public sample credentials cannot remain valid after upgrade. No demo user credentials are seeded or embedded in the application. Configure both bootstrap admin variables together on first deployment; clear them after the account has been created.

## REST API

All REST routes are under `/api/v1`. Authentication uses the same server-side session cookie as MVC. The API is CSRF-protected: keep cookies from every response, call `GET /api/v1/auth/csrf`, and send the returned `headerName`/`token` on state-changing requests. After login, fetch a fresh CSRF token before the next mutation.

| Method | Endpoint | Access |
|---|---|---|
| `GET` | `/api/v1/auth/csrf` | Public |
| `POST` | `/api/v1/auth/register` | Public; creates visitors only |
| `POST` | `/api/v1/auth/login` | Public |
| `POST` | `/api/v1/auth/logout` | Authenticated session |
| `GET`, `POST` | `/api/v1/visitor/requests` | Visitor; submission body requires `hostId`, `purpose`, `visitDate` |
| `POST` | `/api/v1/visitor/requests/{id}/check-in` | Owning visitor |
| `POST` | `/api/v1/visitor/requests/{id}/check-out` | Owning visitor |
| `GET` | `/api/v1/host/requests` | Host's requests only |
| `POST` | `/api/v1/host/requests/{id}/approve` | Assigned host; pending requests only |
| `POST` | `/api/v1/host/requests/{id}/reject` | Assigned host; pending requests only |
| `GET` | `/api/v1/security/requests` | Security; optional `from`, `to`, `status`, `limit` filters |
| `POST` | `/api/v1/security/requests/{id}/check-in` | Security; approved requests only |
| `POST` | `/api/v1/security/requests/{id}/check-out` | Security; checked-in requests only |

JSON errors use RFC 9457 `ProblemDetail` responses. REST list `limit` defaults to 50 and is capped at 100. A request can only be approved/rejected once; check-in/out are conditional database updates, so concurrent duplicate transitions do not succeed.

Example registration:

```json
{
  "name": "Alex Visitor",
  "email": "alex@example.com",
  "password": "use-a-unique-long-password"
}
```

Example visit request:

```json
{
  "hostId": 2,
  "purpose": "Project meeting",
  "visitDate": "2030-01-15"
}
```

## Build and tests

```powershell
mvn test
mvn package
```

Tests use an isolated in-memory H2 database in MySQL compatibility mode; the application runtime remains MySQL-only.
