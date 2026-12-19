# Testing

## Results

`./mvnw test`: 46 tests, 0 failures, 0 errors.

| Group | Tests | Needs | What it proves |
|---|---|---|---|
| IncidentStatusTest | 17 | nothing | All 16 status moves checked: 5 allowed, 11 rejected, plus "closed is final" |
| IncidentServiceTest | 11 | nothing (Mockito) | Permission checks, workflow rules, history and email recipients, with no database |
| DatabaseMigrationTest | 3 | Docker | Flyway builds all tables and indexes; Hibernate schema validation passes |
| IncidentApiTest | 7 | Docker | Registration, login, 401/403/404 rules, audit log of failed logins, full incident life |
| IncidentManagementApplicationTests | 1 | Docker | The application context starts |
| UserAdminApiTest | 7 | Docker | User administration: role changes and disabling take effect immediately, nobody can lock themselves out, every change is audited |

## Approach

- Pure rules and service logic are tested without Spring or a database (milliseconds).
- Anything that depends on real database behavior runs against PostgreSQL 16 started by
  Testcontainers. One container is shared by all integration test classes.
- Each API test creates its own users with random emails, so tests do not collide.
- Role changes are made before login, because the role is stored inside the JWT.

## Security behavior covered end to end

| Situation | Expected | Tested |
|---|---|---|
| No token | 401 | yes |
| Employee at an admin address | 403 | yes |
| Admin at an admin address | 200 | yes |
| Employee tries to assign an incident | 403 | yes |
| Unrelated employee opens or searches for someone else's incident | 404 / 0 results | yes |
| Illegal status jump (for example IN_PROGRESS to CLOSED) | 400 | yes |
| Start work on an unassigned incident | 400 | yes |
| Duplicate registration | 409 | yes |
| Weak password | 400 | yes |
| Failed login | 401 and an audit row | yes |

## Not covered yet

- Redis caching and cache clearing were checked by hand (see performance.md), not by automated tests.
- Email sending was checked by hand with Mailpit. The automated tests run without a mail server,
  so they only log failed emails.
- Concurrent load has not been measured yet.