# Enterprise Incident Management System

![CI](https://github.com/chamodyashakunthala/incident-management-system/actions/workflows/ci.yml/badge.svg)

A REST API for reporting, assigning and tracking application incidents in a company of about
1,000 employees. Built with Java 21, Spring Boot, PostgreSQL, Redis and Docker.

> The system has a REST API and a React web interface. The API is covered by 46 automated tests and
> a Postman collection. The web interface has no automated tests yet (its production build runs in CI).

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
- A React web interface for all of this (incident list, detail, dashboard, user and audit pages)
- Admin user management: list users, change roles,disable accounts (takes effect immediately)

## Architecture

```mermaid
flowchart LR
    Browser["Browser<br/>(React app)"]
    Client["Postman or other<br/>API clients"]
    Nginx["nginx<br/>serves the React build,<br/>forwards /api"]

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

    Browser -->|"HTTP, port 3000"| Nginx
    Nginx -->|"/api requests"| Filter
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

## Screenshots
**Web interface**

![Incident list](docs/images/ui-incidents.png)

![Incident detail with comments and timeline](docs/images/ui-incident-detail.png)

![Dashboard](docs/images/ui-dashboard.png)

![User management](docs/images/ui-users.png)

![Audit log in the web interface](docs/images/ui-audit-log.png)

**CI passes on a clean machine** (46 backend tests and the frontend build, on GitHub Actions)

![CI passing](docs/images/ci-passing.png)

**Role-based access:** an employee calling an admin address gets `403 Forbidden`

![Employee refused at an admin address](docs/images/rbac-forbidden.png)

**Incident timeline:** every assignment and status change is recorded automatically

![Incident timeline](docs/images/incident-timeline.png)

**Audit log** (admins only): logins, failed logins, registrations and assignments

![Audit log](docs/images/audit-log.png)

**Notification emails**, caught by Mailpit in development

![Notification emails in Mailpit](docs/images/emails-mailpit.png)

**Dashboard statistics**

![Dashboard statistics](docs/images/dashboard-stats.png)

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
| Web app | http://localhost:3000 |
| API | http://localhost:8080/api/... |
| Caught emails | http://localhost:8026 |

**4. Create the first admin.** Registration always creates an `EMPLOYEE`, so nobody can make
themselves an admin. Register a user through `POST /api/auth/register`, then promote that user
once, directly in the database:

```
docker exec -it ims-postgres psql -U ims_user -d incident_db -c "UPDATE users SET role = 'ADMIN' WHERE email = 'admin@company.com';"
```

(Use the `POSTGRES_USER` and `POSTGRES_DB` values from your `.env` if you changed them.)
Only the very first admin needs this database command. After that, admins manage other users through
the API (`PATCH /api/admin/users/{id}/role`), and a role change takes effect immediately.

**Stop everything** with `docker compose down`. Your data stays in a Docker volume. Never add
`-v` unless you want to delete the database.

## Tech stack

| Component | Technology |
|---|---|
| Frontend | React, TypeScript, Vite, React Router; served by nginx |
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
frontend/
src/main/resources/db/migration/    Flyway SQL scripts
src/test/                           unit tests and Testcontainers integration tests
loadtest/                           k6 scripts
docs/                               ER diagram, test notes, performance notes
```
## Engineering decisions

Each decision lists what I chose, why, the evidence I have, and the trade-off I accepted.

### 1. PostgreSQL as the only database

**Why.** The data is relational: users, incidents, comments and history rows that reference each
other. I wanted the database itself to refuse invalid data, so the schema uses foreign keys and
`CHECK` constraints (allowed roles, priorities and statuses). I also wanted real transactions:
an incident change and its timeline row are saved together or not at all.

**Why not a document database.** The queries are joins and filters (incidents by status, priority
and assignee, with the reporter and assignee attached). Volume is small: about 18,000 incidents a
year, so there is no scaling problem that would justify giving up constraints and transactions.

**Evidence.** The 3 migration tests check that Flyway builds all tables and indexes, and with
`ddl-auto=validate` the application refuses to start if a Java entity and a table disagree.

**Trade-off.** One database is a single point of failure, and it is not horizontally scaled.

### 2. Flyway migrations, and Hibernate only validates

The schema is created by versioned SQL files (`V1__create_core_tables.sql`), never by Hibernate.
Every schema change is a reviewed file in Git. Hibernate runs in `validate` mode, so a mismatch
fails at startup instead of corrupting data. Editing an applied migration is not allowed; changes
go into a new `V2`, `V3` file.

### 3. A modular monolith, organized by feature

**Why.** One deployable application is enough for the size of the problem: about 50 incidents a
day, and a measured 360 requests per second on a laptop (see Performance). Microservices would add
network calls, distributed transactions and operations work with no benefit at this scale.
Packages are organized by feature (`incident`, `comment`, `audit`, ...) so each feature stays
together and could be split out later if needed.

### 4. JWT authentication, checked against the database on every request

**Why a token.** The client proves who it is with a signed token (JWT), so the server keeps no
session store, and any application instance can answer any request. Passwords are stored only as
BCrypt hashes. BCrypt is slow on purpose (about 100 ms per check), which makes password guessing
expensive for an attacker. Login and registration answer wrong-email and wrong-password the same
way, so the API does not reveal which emails exist.

**Why the database is still checked.** The token only proves identity. On every request the filter
loads the user and uses the **current** role and active flag from the database, not the values
inside the token. A disabled account and a changed role therefore take effect immediately.
I first built it the cheaper way (trusting the role inside the token), which left a demoted admin
or a disabled user with full access for up to 60 minutes, so I changed it. This is covered by
integration tests.

**Cost.** One lookup by email per request (the column has a unique index). I have not re-measured
throughput since adding it (the load tests were run before this change).

**Trade-off I know about.** A single token still cannot be revoked: if someone steals the token of
an account that stays active, it works until it expires (60 minutes). A production system would add
short-lived access tokens with a refresh token, or a deny-list.

### 5. Role rules in two places

Rules that depend only on the role live in one central place (`SecurityConfig`): for example only
`ADMIN` may open `/api/admin/**` or assign an incident. Rules that depend on a specific incident
live in the service: only an admin or the **assigned** engineer may change an incident's status,
and an employee sees only their own incidents. The employee rule is added to every search as one
more condition, so no filter can be used to reach another person's incident.

**Hiding instead of refusing.** Opening or searching for someone else's incident returns
`404 Not Found`, not `403 Forbidden`, so the API does not confirm that the incident exists.

### 6. The status workflow is one rule in one place

Of the 16 possible status moves, 5 are allowed. The rule lives inside the `IncidentStatus` enum
(`canMoveTo`), so it cannot be forgotten in one code path. A unit test checks all 16 moves.
Additional rules: starting work needs an assignee, and a closed incident accepts no new
assignments or comments.

### 7. Activity history in the same transaction, audit log in its own

- **Activity history** (the timeline on an incident) is written in the **same transaction** as the
  change. History and reality can never disagree.
- **The audit log** (logins, failed logins, registrations, assignments) is written in a
  **separate transaction**. A failed login ends in an error, which would roll back a shared
  transaction and erase the evidence of the attempt.

**Trade-off.** Because the audit row is saved separately, the registration audit row has no actor
(the new user is not committed yet when the row is written), so the new user's id is stored as the
audited entity instead.

### 8. Redis caches the dashboard statistics

**Why.** The dashboard is read far more than the data changes: 20 managers refreshing every
30 seconds is about 40 reads per minute, while incidents change only a few hundred times a day.
The dashboard answer takes 5 aggregate queries to compute, so it is worth caching.

**How it stays correct.**
- The cache is cleared **after the database commit**, never before. If it were cleared earlier,
  another request could refill it with old numbers.
- Every cached value also expires after 60 seconds, so a missed clear can never leave stale
  numbers for longer than a minute.
- If Redis is down, the dashboard still answers from PostgreSQL (tested by stopping Redis). Cache
  errors are logged, not thrown.

**Evidence (laptop, 20,000 incidents, small samples).**

| | Median | Samples |
|---|---|---|
| Cache miss (PostgreSQL) | 388 ms | 419, 591, 388, 128, 137 |
| Cache hit (Redis) | 26.5 ms | 27, 26, 111, 21, 20, 128 |

Without the cache, 20 managers would cause about 200 queries a minute. With a 60-second cache that
drops to about 5 (an estimate from the refresh rate, not a separate measurement).

**Trade-offs.** Every incident change clears the whole dashboard cache, so a burst of changes means
a burst of recomputations. A cached value can be up to 60 seconds old only if a clear is missed.
Cached values use Java serialization, so they cannot be read by hand in `redis-cli`.

### 9. Email is asynchronous and happens after the commit

**Why.** Saving an incident takes tens of milliseconds, but sending an email takes 200 to 2,000 ms.
If the request waited, every employee would wait for the mail server, and a hung mail server could
hold a request thread per report until it timed out. At 10 reports per second during an outage that
would use up Tomcat's default 200 request threads and freeze the whole API, not just email.

**How it works.**
- Emails are sent by a separate bounded pool: 2 core threads, 4 maximum, a queue of 100. If the
  queue is full the email is dropped and logged, because blocking a request thread would bring back
  the problem.
- Sending starts only **after the database commit**, so a rolled-back change never sends an email.
- A failed email is logged and never fails the request.
- SMTP timeouts are short (3 s to connect, 5 s to read and write).
- The person who made a change is not emailed about it.

**Evidence.** With every email artificially delayed by 3,000 ms, the first request after a restart
took 4,200 ms (application warm-up), and the following requests took 50 to 92 ms (median 70.5 ms
over six warm requests). A synchronous design would have taken about 3,070 ms. During the 50-user
load test, which created about 930 incidents (and one email each), no email was dropped.

**Trade-off I know about.** The queue is in memory. Queued emails are lost if the application
restarts, and a failed email is not retried. A production system would store notifications in a
database table (the outbox pattern) and retry them, or use a message broker.

### 10. Search with specifications, and what it does not do

Filters (status, priority, assignee, keyword) are optional conditions combined with AND and run in
the database, so only the matching rows are returned. Results are paged and the page size is capped
at 100. The keyword filter escapes the `%` and `_` wildcard characters, so a search for `100%`
matches the text and not everything.

**Known limit.** A keyword search uses `LIKE '%text%'`, which cannot use a normal index, so
PostgreSQL scans the rows. That is fine at this size, but I did **not** load-test keyword search.
At several hundred thousand incidents I would add a `pg_trgm` index or PostgreSQL full-text search.

### 11. Avoiding the N+1 query problem

Each incident has a reporter and an assignee. If they were loaded one by one, a page of 20 incidents
would run one query for the incidents and up to two for each row. The repositories load the incident
and its users together with a join (`@EntityGraph`), and the dashboard asks the database to count
(`GROUP BY`) instead of loading rows. I did not run a query-count measurement, so this is a design
choice, not a measured result.

### 12. Secrets stay out of the code and the image

Database settings and the JWT secret come from environment variables. A local `.env` file is
ignored by Git and by Docker's build context, and `.env.example` documents the names. The
application refuses to start without a JWT secret. The container runs as a non-root user.
Secrets that were committed earlier in this repository's history (a throwaway local database
password) were not rewritten out of history, which is fine for a local-only password and would not
be for a real one.
## API reference

Base URL: `http://localhost:8080`. Every endpoint except `/api/auth/**` and `/actuator/health`
needs the header `Authorization: Bearer <token>`.

| Method | Path | Who | Success | What it does |
|---|---|---|---|---|
| POST | `/api/auth/register` | anyone | 201 | Create an account (always role `EMPLOYEE`) |
| POST | `/api/auth/login` | anyone | 200 | Returns a JWT valid for 60 minutes |
| GET | `/api/users/me` | any logged-in user | 200 | The current user |
| POST | `/api/incidents` | any logged-in user | 201 | Report an incident (starts `OPEN`, unassigned) |
| GET | `/api/incidents` | any logged-in user | 200 | Search and list (see filters below). Employees see only their own |
| GET | `/api/incidents/{id}` | any logged-in user | 200 | One incident (404 if an employee asks for someone else's) |
| PUT | `/api/incidents/{id}/assignee` | `ADMIN` | 200 | Assign to an active support engineer |
| PATCH | `/api/incidents/{id}/status` | `ADMIN` or the assigned engineer | 200 | Move the status along the workflow |
| GET | `/api/incidents/{id}/comments` | anyone who can see the incident | 200 | Comments, oldest first |
| POST | `/api/incidents/{id}/comments` | anyone who can see the incident | 201 | Add a comment (not on a closed incident) |
| GET | `/api/incidents/{id}/activity` | anyone who can see the incident | 200 | Timeline of changes, oldest first |
| GET | `/api/dashboard/stats` | `ADMIN`, `SUPPORT_ENGINEER` | 200 | Statistics (cached in Redis for up to 60 s) |
| GET | `/api/admin/audit-logs` | `ADMIN` | 200 | Paged audit log, newest first |
| GET | `/api/admin/users` | `ADMIN` | 200 | Paged list of users (no password data) |
| PATCH | `/api/admin/users/{id}/role` | `ADMIN` | 200 | Change a user's role (not your own) |
| PATCH | `/api/admin/users/{id}/active` | `ADMIN` | 200 | Disable or enable an account (not your own) |
| GET | `/api/admin/ping` | `ADMIN` | 200 | Simple check that the admin rule works |
| GET | `/actuator/health` | anyone | 200 | Application health |

### Try it in Postman

A ready-made collection is in
[docs/postman/incident-management.postman_collection.json](docs/postman/incident-management.postman_collection.json).
In Postman choose **Import** and select that file. It has 4 folders: auth, one incident from report
to resolution (run in order), search, and admin and monitoring. The expected status code is in each
request name, including the failures it is meant to trigger (400 for an illegal status jump, 403 for
an employee at an admin address).

The login requests save the tokens into collection variables, so you never copy a token by hand.
Tokens last 60 minutes, so run the logins again after that.

**Before the first run**, create the three users the collection expects. Register each one with
`POST /api/auth/register` (password of your choice, at least 8 characters):

| Email | Role needed |
|---|---|
| `admin@company.com` | `ADMIN` |
| `nimal@company.com` | `EMPLOYEE` (the default) |
| `support@company.com` | `SUPPORT_ENGINEER` |

Then promote the first two roles once in the database:

```
docker exec -it ims-postgres psql -U ims_user -d incident_db -c "UPDATE users SET role = 'ADMIN' WHERE email = 'admin@company.com';"
docker exec -it ims-postgres psql -U ims_user -d incident_db -c "UPDATE users SET role = 'SUPPORT_ENGINEER' WHERE email = 'support@company.com';"
```

Finally open the collection's **Variables** tab and type the three passwords into the password
variables. The file itself contains no passwords. If your support engineer's user id is not 4, change
the `assigneeId` variable (find the id with `SELECT id, email, role FROM users;`).

### Search filters

`GET /api/incidents` accepts these optional parameters, combined with AND:

| Parameter | Values |
|---|---|
| `status` | `OPEN`, `IN_PROGRESS`, `RESOLVED`, `CLOSED` |
| `priority` | `CRITICAL`, `HIGH`, `MEDIUM`, `LOW` |
| `assigneeId` | a user id |
| `keyword` | text searched in the title and description, case-insensitive |
| `page`, `size` | page number from 0 (default 0), page size (default 20, capped at 100) |

Example: `GET /api/incidents?status=OPEN&priority=CRITICAL&page=0&size=20`

### Status workflow

```
OPEN -> IN_PROGRESS -> RESOLVED -> CLOSED
          ^   |            |
          |   v            |
        OPEN   <-- (back)  +--> IN_PROGRESS (reopened)
```

Allowed moves: `OPEN -> IN_PROGRESS`, `IN_PROGRESS -> RESOLVED`, `IN_PROGRESS -> OPEN`,
`RESOLVED -> CLOSED`, `RESOLVED -> IN_PROGRESS`. Everything else returns 400. `CLOSED` is final.

### Request examples

Register: `POST /api/auth/register`

```json
{ "fullName": "Nimal Perera", "email": "nimal@company.com", "password": "Password123" }
```

Login: `POST /api/auth/login`

```json
{ "email": "nimal@company.com", "password": "Password123" }
```

The reply contains `token`, `tokenType` (`Bearer`), `expiresInSeconds` (3600) and the `user`.

Report an incident: `POST /api/incidents`

```json
{ "title": "VPN is not connecting", "description": "Timeout when connecting from home.", "priority": "CRITICAL" }
```

Assign: `PUT /api/incidents/1/assignee` with `{ "assigneeId": 4 }`

Change status: `PATCH /api/incidents/1/status` with `{ "status": "IN_PROGRESS" }`

### Error format and status codes

Every error has the same shape:

```json
{
  "timestamp": "2026-12-12T07:40:00.123",
  "status": 400,
  "error": "Bad Request",
  "message": "A closed incident cannot receive new comments",
  "path": "/api/incidents/1/comments"
}
```

| Code | Meaning in this API |
|---|---|
| 400 | Invalid input, or a business rule was broken (illegal status move, assigning a non-engineer) |
| 401 | No token, a bad or expired token, or wrong login |
| 403 | Logged in, but this role (or this user, for a status change) is not allowed |
| 404 | Not found, or an employee asked for an incident that is not theirs |
| 405 | Wrong HTTP method for that address |
| 409 | Email already registered |

## Testing

`./mvnw verify` runs **46 tests, 0 failures**. The integration tests need Docker, because they start
a real PostgreSQL with Testcontainers. The same command runs on every push in GitHub Actions
(about 50 seconds on a clean machine).

| Group | Tests | What it proves |
|---|---|---|
| `IncidentStatusTest` | 17 | All 16 status moves checked: 5 allowed, 11 rejected, plus "closed is final" |
| `IncidentServiceTest` (Mockito) | 11 | Permission checks, workflow rules, history rows and email recipients, with no database |
| `DatabaseMigrationTest` | 3 | Flyway builds all tables and indexes, Hibernate schema validation passes |
| `IncidentApiTest` (MockMvc, real PostgreSQL) | 7 | Registration, login, 401/403/404 rules, audit row for a failed login, a full incident life from report to resolution |
| `IncidentManagementApplicationTests` | 1 | The application context starts |

Two checks I made by breaking the code on purpose (and then undoing it): removing a line from the
status workflow made a test fail, and removing the `ADMIN` rule from `SecurityConfig` made the
security test fail. A test I had never seen fail would prove little.

More detail is in [docs/testing.md](docs/testing.md).

**Not covered by automated tests:** Redis caching and cache clearing, and real email sending. Those
were checked by hand (see [docs/performance.md](docs/performance.md) and
[docs/notifications.md](docs/notifications.md)). The automated tests run without Redis and a mail server.
### 13. The browser keeps the token in sessionStorage

| Option | Survives a refresh | If a script steals it | Cost |
|---|---|---|---|
| Memory only | No | Gone on refresh | A login on every refresh |
| **`sessionStorage` (chosen)** | Yes, per tab | Usable for up to 60 minutes, or until the tab closes | One line of code |
| `localStorage` | Yes, even after the browser closes | Usable for the full 60 minutes, on every tab | The longest exposure |
| `httpOnly` cookie | Yes | Scripts cannot read it | Needs backend changes and CSRF protection |

I chose `sessionStorage` as a middle path. Any script on the page can read it, so a cross-site
scripting bug would leak it. React escapes text by default, and the app never inserts raw HTML.
Because the server checks the user's active flag and role on every request (decision 4), an admin
can disable a leaked account at once. A production system would use an `httpOnly` cookie.

### 14. One address for the browser, and role checks twice

The browser only talks to nginx, which serves the React build and forwards `/api` to the backend
(in development, the Vite dev server does the same). Because there is a single origin, no CORS
configuration was needed, and the API's access rules stayed strict. Hiding a link for the wrong role
is only convenience: the backend returns 403 regardless, and tests cover that.

## Performance

Measured on one laptop. k6, the application, PostgreSQL, Redis and the mail catcher all shared
that machine, so read the numbers as an order of magnitude, not as production capacity.

**Setup.** About 20,000 seeded incidents (roughly one year of traffic). Traffic mix: 70% incident
list, 20% dashboard, 10% create (each create also clears the cache and queues an email). Test data
was deleted afterwards.

| | 50 users, 1 minute | Up to 400 users, 2 m 40 s |
|---|---|---|
| Requests | 4,787 | 57,792 |
| Throughput | 77 requests/s | about 360 requests/s |
| Failed | 0 (0.00%) | 8 (0.01%) |
| Median response | 19.9 ms | 150.6 ms |
| p95 list / dashboard / create | 47 / 66 / 49 ms | 1.95 s / 1.32 s / 1.97 s |
| Slowest request | 1.65 s | 18.45 s |
| Email queue overflows | 0 | 0 |

**What happens under concurrent requests?**
- With 50 concurrent users the API answered in tens of milliseconds, with no failures. All three
  endpoints stayed well under the 500 ms limit I set before the test.
- Pushed to 400 users, the system **slowed down but did not fail**: the application stayed up with no
  errors in its log, and 99.99% of requests succeeded. The 500 ms limit was no longer met (p95 of
  about 1.3 to 2 seconds).
- All three endpoints slowed together, including the cached dashboard. That points to a shared
  resource (request threads, the default 10-connection database pool, or the laptop CPU), but I did
  **not** isolate which one. I did not find the cause of the 8 failed requests either.
- My estimated real peak for 1,000 employees is about 100 requests per second, so this laptop had
  headroom of roughly 3 to 4 times, under test conditions that were harsher than real use.

Details: [docs/load-test.md](docs/load-test.md) and [docs/performance.md](docs/performance.md).

## Known limitations

These are things I know are missing or simplified. I would not hide them in a real project.

- **A stolen token cannot be revoked.** Disabling an account or changing a role is effective
  immediately, but the token of an account that stays active works until it expires (60 minutes).
  A real system would add refresh tokens or a deny-list.
- **The load tests pre-date the per-request user lookup.** The performance numbers were measured
  before the filter started reading the user from the database.
- **No login rate limiting or lockout.** Failed logins are recorded in the audit log, but nothing
  slows an attacker down. There is no password reset.
- **Notifications are best effort.** The email queue is in memory, so queued emails are lost on a
  restart, and failed emails are not retried. Production needs an outbox table or a message broker.
- **Keyword search is not indexed and was not load-tested.** It scans rows with `LIKE`.
- **The comments and activity lists are not paged.** They return everything for one incident,
  which is fine for about 8 entries but unbounded in principle.
- **Whole-cache clearing.** Every incident change clears the whole dashboard cache.
- **Single instance.** I did not test several application instances or a separate database server.
- **Load tests ran on a single laptop.** The bottleneck was not isolated and the 8 failed requests
  were not explained.
- **API tests in Postman were run by hand.** The automated suite covers the same rules, but the
  Postman collection is not part of CI.
- **No frontend tests.** The React app was checked by hand, with no component or browser tests, and it was
    not load tested or checked in several browsers.
- **The token is kept in `sessionStorage`** (see decision 13), not in an `httpOnly` cookie.
- **Audit log IP addresses.** Requests made through the web app pass through nginx, so the audit
  log records nginx's address instead of the real client's. The nginx config already forwards the
  client address in headers, but the backend does not read them yet.