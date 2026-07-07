# Notification Service

A unified backend service that receives a single generic notification payload and routes it to a
user's preferred channels — **Email, SMS, Push, and In-App** — while strictly respecting each
user's opt-in preferences and recording every dispatch attempt to an auditable history table.

Built as a central hub for outbound communications: one API in, correctly-formatted messages out
across four channels, with per-user preference enforcement and full delivery auditing.

---

## Table of contents

- [What it does](#what-it-does)
- [Tech stack](#tech-stack)
- [Structural approach](#structural-approach)
- [Class diagram](#class-diagram)
- [ER diagram](#er-diagram)
- [Data model](#data-model)
- [Build, run, and test](#build-run-and-test)
- [API reference](#api-reference)
- [cURL walkthrough](#curl-walkthrough)
- [Testing](#testing)
- [Design decisions & scope](#design-decisions--scope)

---

## What it does

| Requirement | How it is met |
|-------------|---------------|
| **Unified API endpoint** | A single `POST /api/notifications` accepts a generic payload (`userId`, `title`, `body`, `channels`). |
| **Request validation** | All required fields are validated up front; missing/invalid input returns `400` with per-field messages before any processing. |
| **Multi-channel support** | Four channels — `EMAIL`, `SMS`, `PUSH`, `IN_APP` — each implemented behind a common `NotificationChannel` contract as a mock provider. |
| **User preferences** | Every user has a one-to-one preference record with a per-channel opt-in flag. A channel the user opted out of is **skipped** even when the payload requests it. |
| **Notification history** | Every attempt — success, failure, or preference-skip — is logged with recipient, channel, status, and timestamp for auditing. |

---

## Tech stack

- **Java 21**, **Spring Boot 3.3** (Web, Data JPA, Bean Validation)
- **H2** in-memory database — zero external setup, seeded with demo data on every boot
- **Lombok** — boilerplate reduction
- **JUnit 5 + Mockito + Spring MockMvc** — unit and web-layer tests
- **Maven** — build & dependency management

---

## Structural approach

The service is organised in clean, single-responsibility layers. Each package has one job, and the
dependency direction always points inward (controllers → services → repositories/channels):

```
com.indiagold.notification
├── controller/   REST endpoints — HTTP concerns only (NotificationController, UserController)
├── service/      Business logic — routing + preference enforcement (NotificationService, UserService)
├── channel/      Strategy interface + four mock channel providers
├── entity/       JPA entities (User, UserPreference, NotificationLog)
├── repository/   Spring Data JPA repositories
├── dto/          Request/response payloads; validation annotations live here
├── enums/        ChannelType, DeliveryStatus
├── exception/    Custom exceptions + a global @RestControllerAdvice handler
└── config/       DataSeeder — demo users created on startup
```

### The core routing flow — `NotificationService.dispatch(...)`

1. **Resolve the user.** Look up by `userId`; a missing user yields a `404`.
2. **Iterate the requested channels** (deduplicated, order preserved). For each channel:
   - **Opted out?** → record `SKIPPED_PREFERENCE`; the provider is *never invoked*.
   - **Opted in?** → invoke the matching `NotificationChannel.send(...)`:
     - Provider returns normally → `SUCCESS`.
     - Provider throws `NotificationDeliveryException` → `FAILED`. The exception is caught so a
       single failing channel **does not** abort the others.
3. **Audit everything.** All per-channel outcomes are written to `notification_logs` in one batch.
4. **Respond** with a per-channel status breakdown so the caller sees exactly what happened.

### Why a strategy interface for channels

`NotificationChannel` is a strategy contract implemented by four Spring `@Component`s
(`EmailChannelProvider`, `SmsChannelProvider`, `PushChannelProvider`, `InAppChannelProvider`).
Spring injects **all** of them into the service as a `List<NotificationChannel>`, which is indexed
by `ChannelType` once at startup.

The payoff: **adding a fifth channel (e.g. WhatsApp) is a single new class.** No `switch`
statements to extend, no changes to the router, controller, or DTOs — the new provider is
discovered automatically. This is the Open/Closed Principle applied to channel routing.

---

## Class diagram

```mermaid
classDiagram
    class NotificationController {
        -NotificationService notificationService
        +send(NotificationRequest) NotificationResponse
        +history(Long userId) List~NotificationHistoryItem~
    }

    class UserController {
        -UserService userService
        +create(UserRequest) UserResponse
        +list() List~UserResponse~
        +get(Long id) UserResponse
        +updatePreferences(Long id, PreferenceUpdateRequest) UserResponse
    }

    class NotificationService {
        -UserRepository userRepository
        -NotificationLogRepository notificationLogRepository
        -List~NotificationChannel~ channelProviders
        -Map~ChannelType, NotificationChannel~ providersByType
        +dispatch(NotificationRequest) NotificationResponse
        +getHistory(Long userId) List~NotificationHistoryItem~
        -isOptedIn(UserPreference, ChannelType) boolean
    }

    class UserService {
        -UserRepository userRepository
        +createUser(UserRequest) UserResponse
        +listUsers() List~UserResponse~
        +getUser(Long id) UserResponse
        +updatePreferences(Long id, PreferenceUpdateRequest) UserResponse
    }

    class NotificationChannel {
        <<interface>>
        +getType() ChannelType
        +send(User, String title, String body) void
    }

    class EmailChannelProvider
    class SmsChannelProvider
    class PushChannelProvider
    class InAppChannelProvider

    NotificationChannel <|.. EmailChannelProvider
    NotificationChannel <|.. SmsChannelProvider
    NotificationChannel <|.. PushChannelProvider
    NotificationChannel <|.. InAppChannelProvider

    class User {
        -Long id
        -String name
        -String email
        -String phone
        -UserPreference preference
        -LocalDateTime createdAt
    }

    class UserPreference {
        -Long id
        -User user
        -boolean emailOptIn
        -boolean smsOptIn
        -boolean pushOptIn
        -boolean inAppOptIn
    }

    class NotificationLog {
        -Long id
        -Long recipientId
        -ChannelType channel
        -DeliveryStatus status
        -String title
        -String body
        -String failureReason
        -LocalDateTime dispatchedAt
    }

    class ChannelType {
        <<enumeration>>
        EMAIL
        SMS
        PUSH
        IN_APP
    }

    class DeliveryStatus {
        <<enumeration>>
        SUCCESS
        FAILED
        SKIPPED_PREFERENCE
    }

    NotificationController --> NotificationService
    UserController --> UserService
    NotificationService --> NotificationChannel : routes via
    NotificationService --> User
    NotificationService --> NotificationLog : writes
    UserService --> User
    User "1" --> "0..1" UserPreference : has
    NotificationLog --> ChannelType
    NotificationLog --> DeliveryStatus
    UserPreference --> ChannelType : opts into
```

> Also available as a standalone file: [`docs/CLASS_DIAGRAM.md`](docs/CLASS_DIAGRAM.md)

---

## ER diagram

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
        bigint user_id FK "unique, one-to-one"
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

- `users` → `user_preferences` : **one-to-one** — a user has exactly one preference record,
  created alongside the user at signup.
- `users` → `notification_logs` : **one-to-many** — a user accumulates many audit rows, one per
  channel per dispatch attempt.

> Also available as a standalone file: [`docs/ER_DIAGRAM.md`](docs/ER_DIAGRAM.md)

---

## Data model

| Entity | Purpose |
|--------|---------|
| **User** | Basic profile — `name`, `email`, `phone`, `createdAt`. |
| **UserPreference** | One-to-one with `User`. A boolean opt-in flag per channel (`emailOptIn`, `smsOptIn`, `pushOptIn`, `inAppOptIn`). This is the record the router consults on every dispatch. |
| **NotificationLog** | The audit trail. One row per channel per dispatch attempt: `recipientId`, `channel`, `status`, `title`, `body`, `failureReason`, `dispatchedAt`. |

### Seeded demo users

H2 is in-memory, so the app seeds four users fresh on every startup:

| id | name         | email                | phone           | email | sms | push | in-app |
|----|--------------|----------------------|-----------------|:-----:|:---:|:----:|:------:|
| 1  | Alice Sharma | alice@indiagold.co   | +91-9000000001  | ✅ | ✅ | ✅ | ✅ |
| 2  | Bob Verma    | bob@indiagold.co     | +91-9000000002  | ✅ | ❌ | ✅ | ✅ |
| 3  | Carol Iyer   | carol@indiagold.co   | +91-9000000003  | ✅ | ✅ | ❌ | ❌ |
| 4  | Dave Singh   | dave@indiagold.co    | *(blank)*       | ✅ | ✅ | ✅ | ✅ |

- **Bob** demonstrates the preference-skip path (opted out of SMS).
- **Dave** has no phone number, so requesting SMS for him demonstrates a genuine provider
  `FAILED` outcome — distinct from a preference skip.

---

## Build, run, and test

**Prerequisites:** JDK 21 and Maven on your `PATH`.

```bash
# 1. Compile
mvn clean compile

# 2. Run the unit + web-layer tests
mvn test

# 3. Package the runnable jar
mvn -DskipTests package

# 4a. Run the packaged jar (defaults to port 8080)
java -jar target/notification-service.jar

# 4b. …or run directly without packaging
mvn spring-boot:run

# If port 8080 is taken, pick another:
java -jar target/notification-service.jar --server.port=8090
```

Once running, the startup log prints the H2 console location. Browse the live tables at
`http://localhost:8080/h2-console` — JDBC URL `jdbc:h2:mem:notificationdb`, user `sa`, blank
password.

---

## API reference

Base URL: `http://localhost:8080` (adjust the port if you overrode it).

### `POST /api/notifications` — send a notification (the core endpoint)

**Request body:**
```json
{
  "userId": 1,
  "title": "Welcome",
  "body": "Thanks for signing up",
  "channels": ["EMAIL", "SMS", "PUSH", "IN_APP"]
}
```

All four fields are required. `channels` must be a non-empty subset of
`EMAIL`, `SMS`, `PUSH`, `IN_APP`. Requesting a channel the user opted out of is **not** an error —
it returns as `SKIPPED_PREFERENCE`, per the specification.

**Response `200`:**
```json
{
  "userId": 1,
  "title": "Welcome",
  "results": [
    { "channel": "EMAIL",  "status": "SUCCESS",             "reason": null },
    { "channel": "SMS",    "status": "SKIPPED_PREFERENCE",  "reason": "User has opted out of SMS" }
  ]
}
```

**Error responses:** `400` (validation) with per-field messages; `404` when the user does not exist.

### `GET /api/notifications/history/{userId}` — audit history

Returns every past dispatch attempt for the user (success, failed, skipped), most recent first.

### Supporting user endpoints

| Method | Path | Purpose |
|--------|------|---------|
| `GET`  | `/api/users` | List all users with their current preferences. |
| `GET`  | `/api/users/{id}` | Fetch a single user + preferences. |
| `POST` | `/api/users` | Create a user (all channels default to opted-in). |
| `PUT`  | `/api/users/{id}/preferences` | Toggle opt-in flags (partial update — omit a field to leave it unchanged). |

Create-user body:
```json
{ "name": "Eve", "email": "eve@indiagold.co", "phone": "+91-9000000005" }
```
Preference-update body:
```json
{ "smsOptIn": false }
```

---

## cURL walkthrough

```bash
BASE=http://localhost:8080

# See the seeded users and their preferences
curl -s $BASE/api/users

# Alice — opted into everything -> all four channels SUCCESS
curl -s -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" \
  -d '{"userId":1,"title":"Welcome","body":"Hello Alice","channels":["EMAIL","SMS","PUSH","IN_APP"]}'

# Bob — opted out of SMS -> EMAIL SUCCESS, SMS SKIPPED_PREFERENCE (even though requested)
curl -s -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" \
  -d '{"userId":2,"title":"Offer","body":"50% off","channels":["EMAIL","SMS"]}'

# Dave — opted into SMS but has no phone on file -> provider FAILED (not a preference skip)
curl -s -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" \
  -d '{"userId":4,"title":"Alert","body":"Check now","channels":["SMS"]}'

# Missing required fields -> 400 with field-level messages
curl -s -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" -d '{"title":"x"}'

# Unknown user -> 404
curl -s -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" \
  -d '{"userId":999,"title":"x","body":"y","channels":["EMAIL"]}'

# Turn Bob's SMS back on, then re-send -> now SUCCESS
curl -s -X PUT $BASE/api/users/2/preferences \
  -H "Content-Type: application/json" -d '{"smsOptIn":true}'
curl -s -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" \
  -d '{"userId":2,"title":"Offer","body":"50% off","channels":["SMS"]}'

# Inspect Bob's audit history
curl -s $BASE/api/notifications/history/2
```

**Using Postman instead?** Every request above maps 1:1: set the method + URL, add header
`Content-Type: application/json`, and paste the JSON into Body → raw → JSON.

---

## Testing

Unit tests focus on the two pieces the assignment calls out — **routing** and **preference logic** —
plus request validation at the web layer.

| Test class | Scope | What it verifies |
|------------|-------|------------------|
| `NotificationServiceTest` | Mockito, no Spring context | Preference-skip suppresses the provider call; opted-in sends log `SUCCESS`; provider exceptions are caught and logged `FAILED`; unknown users throw; duplicate channels in one request are deduplicated. |
| `NotificationControllerTest` | `@WebMvcTest` (MockMvc) | Missing fields → `400`; unknown user → `404`; a valid request → `200` with the per-channel result breakdown. |
| `NotificationServiceApplicationTests` | Full context | Application context boots cleanly (smoke test). |

Run the whole suite:
```bash
mvn test
```

---

## Design decisions & scope

- **Mock channel providers.** Per the brief, each provider simulates its dispatch (it logs the
  message to the console) rather than integrating a real SMTP server / SMS gateway / FCM.
  `EmailChannelProvider` and `SmsChannelProvider` additionally simulate a realistic failure mode
  (no email / phone on file), so the `FAILED` branch of the audit log has genuine coverage.
  Swapping a mock for a real integration touches only that one class.
- **H2 in-memory by design.** Chosen for instant, dependency-free setup. Because the schema is
  plain JPA, moving to Postgres/MySQL is a `pom.xml` + `application.yml` change — no code edits.
- **One failing channel never blocks the rest.** Dispatch is best-effort per channel: a failure on
  SMS still lets Email/Push/In-App proceed, and every outcome is independently audited.
- **Preferences are enforced in the service, not the controller.** The API stays a thin transport
  layer; all opt-in enforcement lives in one place (`NotificationService`), which keeps the rule
  testable in isolation.
