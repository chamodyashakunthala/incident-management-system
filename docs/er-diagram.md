# Database ER Diagram

```mermaid
erDiagram
    USERS ||--o{ INCIDENTS : reports
    USERS |o--o{ INCIDENTS : "is assigned"
    INCIDENTS ||--o{ COMMENTS : has
    USERS ||--o{ COMMENTS : writes
    INCIDENTS ||--o{ INCIDENT_ACTIVITY : records
    USERS ||--o{ INCIDENT_ACTIVITY : performs
    USERS |o--o{ AUDIT_LOGS : triggers

    USERS {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar password_hash
        varchar role
        boolean active
        timestamp created_at
    }
    INCIDENTS {
        bigint id PK
        varchar title
        text description
        varchar priority
        varchar status
        bigint reporter_id FK
        bigint assignee_id FK
        timestamp created_at
        timestamp updated_at
        timestamp resolved_at
    }
    COMMENTS {
        bigint id PK
        bigint incident_id FK
        bigint author_id FK
        text content
        timestamp created_at
    }
    INCIDENT_ACTIVITY {
        bigint id PK
        bigint incident_id FK
        bigint actor_id FK
        varchar action_type
        varchar old_value
        varchar new_value
        timestamp created_at
    }
    AUDIT_LOGS {
        bigint id PK
        bigint actor_id FK
        varchar action
        varchar entity_type
        bigint entity_id
        text details
        varchar ip_address
        timestamp created_at
    }
```