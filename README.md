# Notification Service — Indiagold Backend Engineering Assignment

A unified backend hub that receives a single notification payload and routes it to a user's
Email, SMS, Push, and In-App channels — while strictly respecting each user's opt-in preferences,
and auditing every dispatch attempt.

## Tech stack

- Java 21, Spring Boot 3.3 (Web, Data JPA, Validation)
- H2 in-memory database (zero setup — resets on every restart, seeded with demo data)
- Lombok
- JUnit 5 + Mockito + Spring MockMvc for tests
- Maven

## Architecture

```
com.indiagold.notification
├── controller/      REST endpoints (NotificationController, UserController)
├── service/         business logic (NotificationService, UserService)
├── channel/         NotificationChannel strategy interface + 4 mock providers
├── entity/          JPA entities (User, UserPreference, NotificationLog)
├── repository/      Spring Data JPA repositories
├── dto/             request/response payloads (validation lives here)
├── enums/           ChannelType, DeliveryStatus
├── exception/       custom exceptions + @RestControllerAdvice global handler
└── config/          DataSeeder (demo users on boot)
```

**Routing flow (`NotificationService.dispatch`)**:
1. Look up the user; 404 if not found.
2. For each requested channel (deduplicated), check the user's `UserPreference`.
   - Opted out → record `SKIPPED_PREFERENCE`, provider is never called.
   - Opted in → call the matching `NotificationChannel.send(...)`.
     - Provider succeeds → `SUCCESS`.
     - Provider throws `NotificationDeliveryException` → `FAILED` (caught, does not fail the
       whole request — other channels still get attempted).
3. Every outcome (success/failed/skipped) is persisted to `notification_logs` in one batch.
4. Response returns per-channel status so the caller can see exactly what happened.

**Why a strategy interface for channels?** `NotificationChannel` is implemented by four
`@Component`s (`EmailChannelProvider`, `SmsChannelProvider`, `PushChannelProvider`,
`InAppChannelProvider`). Spring injects all of them as a `List<NotificationChannel>`, and the
service indexes them by `ChannelType` at startup. Adding a new channel is one new class — no
routing code changes.

Diagrams: [Class Diagram](docs/CLASS_DIAGRAM.md) · [ER Diagram](docs/ER_DIAGRAM.md)

## Data model

- **User** — profile (name, email, phone).
- **UserPreference** — one-to-one with User; boolean opt-in flag per channel.
- **NotificationLog** — one row per channel per dispatch attempt: recipient, channel, status
  (`SUCCESS` / `FAILED` / `SKIPPED_PREFERENCE`), title, body, failure reason, timestamp.

## Seeded demo users

The app seeds 4 users on startup (H2 is in-memory, so this runs fresh every time):

| id | name        | email                | phone           | email | sms   | push  | in-app |
|----|-------------|-----------------------|-----------------|-------|-------|-------|--------|
| 1  | Alice Sharma| alice@indiagold.co    | +91-9000000001  | ✅    | ✅    | ✅    | ✅     |
| 2  | Bob Verma   | bob@indiagold.co      | +91-9000000002  | ✅    | ❌    | ✅    | ✅     |
| 3  | Carol Iyer  | carol@indiagold.co    | +91-9000000003  | ✅    | ✅    | ❌    | ❌     |
| 4  | Dave Singh  | dave@indiagold.co     | *(blank)*       | ✅    | ✅    | ✅    | ✅     |

Bob demonstrates preference-skip on SMS. Dave has no phone number, so an SMS request for him
demonstrates a genuine provider `FAILED` outcome (as opposed to a preference skip).

## Build, run, test

Requires JDK 21 and Maven (a wrapper is not bundled; use system `mvn`).

```bash
# compile
mvn clean compile

# run unit + web-layer tests
mvn test

# package the runnable jar
mvn -DskipTests package

# run it (defaults to port 8080; use --server.port to change if it's taken)
java -jar target/notification-service.jar
# or, without packaging first:
mvn spring-boot:run
```

The app boots with H2 in-memory — the console log will show `H2 console available at
'/h2-console'` (JDBC URL `jdbc:h2:mem:notificationdb`, user `sa`, empty password) if you want to
inspect tables directly.

## API reference

### `POST /api/notifications` — send a notification

Request:
```json
{
  "userId": 1,
  "title": "Welcome",
  "body": "Thanks for signing up",
  "channels": ["EMAIL", "SMS", "PUSH", "IN_APP"]
}
```

All four fields are required (`userId`, `title`, `body`, non-empty `channels`) — missing fields
return `400` with per-field messages. `channels` must be a subset of `EMAIL`, `SMS`, `PUSH`,
`IN_APP`; requesting a channel a user opted out of does not error — it comes back as
`SKIPPED_PREFERENCE` in the response, per spec.

Response `200`:
```json
{
  "userId": 1,
  "title": "Welcome",
  "results": [
    {"channel": "EMAIL", "status": "SUCCESS", "reason": null},
    {"channel": "SMS", "status": "SKIPPED_PREFERENCE", "reason": "User has opted out of SMS"}
  ]
}
```

### `GET /api/notifications/history/{userId}` — audit log for a user

Returns every past dispatch attempt (success, failed, skipped) for that user, most recent first.

### `GET /api/users` — list seeded users + their current preferences

### `GET /api/users/{id}` — a single user + preferences

### `POST /api/users` — create a new user (all channels default to opted-in)
```json
{"name": "Eve", "email": "eve@indiagold.co", "phone": "+91-9000000005"}
```

### `PUT /api/users/{id}/preferences` — toggle opt-in flags (partial update; omit fields to leave unchanged)
```json
{"smsOptIn": false}
```

## cURL walkthrough

```bash
BASE=http://localhost:8080

# see seeded users and their preferences
curl -s $BASE/api/users | jq

# Alice: opted into everything -> all SUCCESS
curl -s -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" \
  -d '{"userId":1,"title":"Welcome","body":"Hello Alice","channels":["EMAIL","SMS","PUSH","IN_APP"]}' | jq

# Bob: opted out of SMS -> EMAIL succeeds, SMS is SKIPPED_PREFERENCE even though it was requested
curl -s -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" \
  -d '{"userId":2,"title":"Offer","body":"50% off","channels":["EMAIL","SMS"]}' | jq

# Dave: opted into SMS but has no phone on file -> provider FAILED (not a preference skip)
curl -s -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" \
  -d '{"userId":4,"title":"Alert","body":"Check now","channels":["SMS"]}' | jq

# missing required fields -> 400 with field-level messages
curl -s -w "\n%{http_code}\n" -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" -d '{"title":"x"}'

# unknown user -> 404
curl -s -w "\n%{http_code}\n" -X POST $BASE/api/notifications \
  -H "Content-Type: application/json" \
  -d '{"userId":999,"title":"x","body":"y","channels":["EMAIL"]}'

# turn Bob's SMS back on, then re-send
curl -s -X PUT $BASE/api/users/2/preferences -H "Content-Type: application/json" -d '{"smsOptIn":true}'
curl -s -X POST $BASE/api/notifications -H "Content-Type: application/json" \
  -d '{"userId":2,"title":"Offer","body":"50% off","channels":["SMS"]}' | jq

# audit history for Bob
curl -s $BASE/api/notifications/history/2 | jq
```

A Postman collection isn't included, but every request above maps 1:1 to a Postman request:
method + URL + `Content-Type: application/json` header + raw JSON body.

## Testing

- `NotificationServiceTest` (Mockito, no Spring context) — the core assignment logic:
  preference-skip suppresses the provider call, successful sends are logged `SUCCESS`, provider
  exceptions are caught and logged `FAILED`, unknown users throw, duplicate channels in one
  request are deduplicated.
- `NotificationControllerTest` (`@WebMvcTest`) — validation returns `400`, missing user returns
  `404`, a valid request returns `200` with per-channel results.
- `NotificationServiceApplicationTests` — full context boot smoke test.

Run everything: `mvn test`.

## Notes on scope

- Channel providers are mocks (they log to console) per the assignment brief — no real SMTP/SMS
  gateway/FCM integration. Swapping a mock for a real provider only touches that one class.
  `EmailChannelProvider`/`SmsChannelProvider` simulate a realistic failure mode (missing
  email/phone on file) so the `FAILED` path in the audit log has real coverage.
- H2 is in-memory by design for this assignment (instant setup, no external DB dependency) — the
  schema is plain JPA so swapping to Postgres/MySQL is a `pom.xml` + `application.yml` change,
  nothing in the code.
