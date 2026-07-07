# Class Diagram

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

    class EmailChannelProvider {
        +getType() ChannelType
        +send(User, String, String) void
    }
    class SmsChannelProvider {
        +getType() ChannelType
        +send(User, String, String) void
    }
    class PushChannelProvider {
        +getType() ChannelType
        +send(User, String, String) void
    }
    class InAppChannelProvider {
        +getType() ChannelType
        +send(User, String, String) void
    }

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
    NotificationService --> NotificationChannel : uses
    NotificationService --> UserRepository
    NotificationService --> NotificationLogRepository
    UserService --> UserRepository
    User "1" --> "0..1" UserPreference : has
    NotificationLog --> ChannelType
    NotificationLog --> DeliveryStatus
    UserPreference --> ChannelType : opts into
```

**Key design point:** `NotificationChannel` is a strategy interface. `NotificationService` holds an
injected `List<NotificationChannel>` (Spring auto-collects every `@Component` bean implementing it)
and indexes them by `ChannelType` at startup. Adding a 5th channel (e.g. WhatsApp) means writing one
new class — the router, controller, and DTOs never change.
