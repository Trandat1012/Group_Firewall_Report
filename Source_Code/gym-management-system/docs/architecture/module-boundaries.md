# Module Boundaries

| Module | Responsibility |
|---|---|
| `auth` | Accounts, authentication, authorization, JWT and refresh tokens |
| `member` | Member information, profiles and management |
| `membership` | Packages, memberships, registration history, renewal, status and related payment records |
| `trainer` | Trainer profiles, availability and reviews |
| `booking` | Requests, accept/reject/cancel, appointments and training-session completion |
| `notification` | System, booking and membership notifications; future push integration |
| `shared` | Cross-cutting configuration, security, error handling, web, audit and pagination support |

Each business module owns its domain, repositories, services, DTOs, and controllers under `com.gymmanagement.api.<module>`. Modules run in one process and share `gym_db`; direct dependencies should still follow explicit domain boundaries rather than bypassing another module's application layer.
