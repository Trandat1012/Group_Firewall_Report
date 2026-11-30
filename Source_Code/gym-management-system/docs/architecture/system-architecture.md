# System Architecture

The system is a monorepo with a Flutter client and one modular-monolith Spring Boot application.

```text
Flutter mobile app ----\
                        >---- gym-api ---- gym_db
Browser (Admin Web) ---/
```

- `gym-api` is the only backend entry point and deployable backend unit.
- The Flutter app calls `gym-api` directly for guest, member, and trainer workflows.
- Admin Web is served by Spring MVC/Thymeleaf inside `gym-api`; there is no separate Admin Web service.
- Business code is separated into `auth`, `member`, `membership`, `trainer`, `booking`, and `notification` modules.
- Cross-cutting code lives in `shared`; modules communicate in-process rather than through HTTP clients.
- All modules persist to the single `gym_db` database while retaining explicit package boundaries.
- `gym-api` connects directly to the configured local or Aiven MySQL instance; API and Admin Web share port `8080`.

Module boundaries should remain clear enough to support a future extraction only when operational needs justify it.
