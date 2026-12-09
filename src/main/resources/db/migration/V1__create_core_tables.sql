CREATE TABLE users (
                       id            BIGSERIAL PRIMARY KEY,
                       full_name     VARCHAR(100) NOT NULL,
                       email         VARCHAR(150) NOT NULL UNIQUE,
                       password_hash VARCHAR(255) NOT NULL,
                       role          VARCHAR(20)  NOT NULL
                           CHECK (role IN ('ADMIN', 'EMPLOYEE', 'SUPPORT_ENGINEER')),
                       active        BOOLEAN      NOT NULL DEFAULT TRUE,
                       created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE incidents (
                           id          BIGSERIAL PRIMARY KEY,
                           title       VARCHAR(200) NOT NULL,
                           description TEXT         NOT NULL,
                           priority    VARCHAR(10)  NOT NULL
                               CHECK (priority IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW')),
                           status      VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                               CHECK (status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED', 'CLOSED')),
                           reporter_id BIGINT       NOT NULL REFERENCES users (id),
                           assignee_id BIGINT       REFERENCES users (id),
                           created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           resolved_at TIMESTAMP
);

CREATE TABLE comments (
                          id          BIGSERIAL PRIMARY KEY,
                          incident_id BIGINT    NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
                          author_id   BIGINT    NOT NULL REFERENCES users (id),
                          content     TEXT      NOT NULL,
                          created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE incident_activity (
                                   id          BIGSERIAL PRIMARY KEY,
                                   incident_id BIGINT      NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
                                   actor_id    BIGINT      NOT NULL REFERENCES users (id),
                                   action_type VARCHAR(30) NOT NULL,
                                   old_value   VARCHAR(100),
                                   new_value   VARCHAR(100),
                                   created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE audit_logs (
                            id          BIGSERIAL PRIMARY KEY,
                            actor_id    BIGINT REFERENCES users (id),
                            action      VARCHAR(50) NOT NULL,
                            entity_type VARCHAR(30),
                            entity_id   BIGINT,
                            details     TEXT,
                            ip_address  VARCHAR(45),
                            created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_incidents_status      ON incidents (status);
CREATE INDEX idx_incidents_priority    ON incidents (priority);
CREATE INDEX idx_incidents_assignee    ON incidents (assignee_id);
CREATE INDEX idx_incidents_reporter    ON incidents (reporter_id);
CREATE INDEX idx_incidents_created_at  ON incidents (created_at);
CREATE INDEX idx_comments_incident     ON comments (incident_id);
CREATE INDEX idx_activity_incident     ON incident_activity (incident_id);
CREATE INDEX idx_audit_created_at      ON audit_logs (created_at);