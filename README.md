# Enterprise Incident Management System

![CI](https://github.com/chamodyashakunthala/incident-management-system/actions/workflows/ci.yml/badge.svg)

A REST API for reporting, assigning and tracking application incidents in a company of about
1,000 employees. Built with Java 21, Spring Boot, PostgreSQL, Redis and Docker.

> API only: there is no web frontend yet. Everything was tested through Postman and automated tests.

## The problem

When an internal application fails, employees report it by email or chat. Reports get lost,
nobody knows who owns an incident, managers cannot see how many critical incidents are open,
and there is no record of who did what.

This system gives one place to report, assign and track incidents, with role-based access,
automatic notifications, and an audit trail.

Rough size of the problem (assumptions for 1,000 employees):

| Quantity | Estimate |
|---|---|
| New incidents per day | about 50 (5% of employees) |
| Incidents per year | about 18,000 |
| Peak during an outage | about 200 reports in 10 minutes |
| Dashboard readers | 20 managers refreshing every 30 s |

## Features

- Registration and login with JWT tokens (60-minute lifetime)
- Three roles: **Admin**, **Employee**, **Support Engineer**
- Create incidents with a priority: Critical, High, Medium, Low
- Admin assigns an incident to a support engineer
- Status workflow: `OPEN -> IN_PROGRESS -> RESOLVED -> CLOSED` (illegal jumps are rejected)
- Comments on incidents, and an automatic activity timeline per incident
- Email notifications (sent asynchronously, after the database commit)
- Dashboard statistics for admins and support engineers (cached in Redis)
- Search and filter by status, priority, assignee and keyword, with pagination
- Audit log of logins, failed logins, registrations and assignments (admins only)

## Architecture

```mermaid
flowchart LR
    Client["Client<br/>(Postman, future UI)"]

    subgraph App["Spring Boot application"]
        Filter["JWT filter<br/>and role rules"]
        Controllers["REST controllers"]
        Services["Services<br/>(business rules)"]
        Repos["JPA repositories"]
        Events(("Events<br/>published after commit"))
        Mail["Async mail pool<br/>2 workers, queue of 100"]
    end

    PG[("PostgreSQL 16<br/>schema from Flyway")]
    Redis[("Redis 7<br/>dashboard cache")]
    SMTP["SMTP server<br/>(Mailpit in development)"]

    Client -->|"HTTP + Bearer token"| Filter
    Filter --> Controllers
    Controllers --> Services
    Services --> Repos
    Repos --> PG
    Services -->|"cache read / fill"| Redis
    Services -->|"publish"| Events
    Events -->|"clear cache"| Redis
    Events -->|"notification"| Mail
    Mail --> SMTP
```

**How the parts communicate**

1. A request arrives with a `Bearer` token. The JWT filter verifies the signature and expiry and
   puts the user's email and role into the security context.
2. Role rules (for example `/api/admin/**` needs `ADMIN`) are checked before the controller runs.
   Rules that depend on a specific incident, such as "only the assigned engineer may change the
   status", are checked in the service.
3. The service applies the business rules and writes to PostgreSQL in one transaction. The
   activity-timeline row is written in the same transaction as the change.
4. Only **after the transaction commits**, the service's events are handled: the dashboard cache
   is cleared and a notification email is queued. A rolled-back change never clears the cache or
   sends an email.
5. Emails are sent by a small separate thread pool, so a slow mail server cannot slow the API.
6. Audit rows are written in their own transaction, so a failed login is still recorded even
   though the request ends with an error.

The database design is in [docs/er-diagram.md](docs/er-diagram.md).

## Quick start

Requirements: Docker Desktop (with Compose). Nothing else is needed to run the system.

**1. Create your private settings file** from the template:

```powershell
copy .env.example .env
```

On macOS or Linux use `cp .env.example .env`. Then open `.env` and set a real
`POSTGRES_PASSWORD`, and a `JWT_SECRET` of at least 32 random characters. The `.env` file is
ignored by Git and never copied into the Docker image.

**2. Start everything:**

```
docker compose up -d --build
```

This starts PostgreSQL, Redis, a local mail catcher (Mailpit) and the application.
The first build takes a few minutes.

**3. Check it:**

| What | Address |
|---|---|
| Health check | http://localhost:8080/actuator/health (should show `"status":"UP"`) |
| API | http://localhost:8080/api/... |
| Caught emails | http://localhost:8026 |

**4. Create the first admin.** Registration always creates an `EMPLOYEE`, so nobody can make
themselves an admin. Register a user through `POST /api/auth/register`, then promote that user
once, directly in the database:

```
docker exec -it ims-postgres psql -U ims_user -d incident_db -c "UPDATE users SET role = 'ADMIN' WHERE email = 'admin@company.com';"
```

(Use the `POSTGRES_USER` and `POSTGRES_DB` values from your `.env` if you changed them.)
Support engineers are created the same way, with `SUPPORT_ENGINEER`. Log in again after a role
change, because the role is stored inside the token.

**Stop everything** with `docker compose down`. Your data stays in a Docker volume. Never add
`-v` unless you want to delete the database.

## Tech stack

| Component | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4 (Web, Security, Data JPA, Validation, Actuator, Mail, Cache) |
| Database | PostgreSQL 16, schema managed with Flyway |
| Cache | Redis 7 |
| Authentication | JWT (jjwt), BCrypt password hashing |
| Testing | JUnit 5, Mockito, AssertJ, MockMvc, Testcontainers |
| Load testing | k6 |
| Containers | Docker, Docker Compose (multi-stage Dockerfile) |
| CI | GitHub Actions |
| API testing | Postman |

## Project layout

The code is organized by feature, not by layer:

```
src/main/java/com/chamodya/incident_management/
    auth/           registration, login, JWT creation and the JWT filter
    user/           users, roles
    incident/       incidents, status workflow, search, assignment
    comment/        comments on incidents
    activity/       per-incident timeline
    audit/          system-wide audit log
    notification/   asynchronous email sending
    dashboard/      statistics and the Redis cache
    common/         security rules, error handling, shared configuration
src/main/resources/db/migration/    Flyway SQL scripts
src/test/                           unit tests and Testcontainers integration tests
loadtest/                           k6 scripts
docs/                               ER diagram, test notes, performance notes
```