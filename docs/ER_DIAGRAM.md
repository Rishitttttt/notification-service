# Entity-Relationship Diagram

```mermaid
erDiagram
    USERS ||--o| USER_PREFERENCES : has
    USERS ||--o{ NOTIFICATION_LOGS : receives

    USERS {
        bigint id PK
        varchar name
        varchar email UK
        varchar phone
        timestamp created_at
    }

    USER_PREFERENCES {
        bigint id PK
        bigint user_id FK "UK, one-to-one"
        boolean email_opt_in
        boolean sms_opt_in
        boolean push_opt_in
        boolean in_app_opt_in
    }

    NOTIFICATION_LOGS {
        bigint id PK
        bigint recipient_id FK
        varchar channel "EMAIL | SMS | PUSH | IN_APP"
        varchar status "SUCCESS | FAILED | SKIPPED_PREFERENCE"
        varchar title
        varchar body
        varchar failure_reason
        timestamp dispatched_at
    }
```

- `users.id` -> `user_preferences.user_id` : one user has exactly one preference record (created
  together at signup).
- `users.id` -> `notification_logs.recipient_id` : one user can have many audit log rows, one per
  channel per dispatch attempt (no FK constraint enforced in the entity so history rows survive
  even if a user record is later removed, matching typical audit-log semantics).
