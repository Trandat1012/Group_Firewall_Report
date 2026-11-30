# API Conventions

- `gym-api` exposes public APIs under `/api/v1/...`; clients call it directly.
- Payloads use JSON and timestamps use ISO 8601 UTC.
- Error responses use the shared JSON envelope from `shared.exception`.
- Controllers stay inside their owning domain module.
- Module-to-module calls are in-process application-service calls.
- Swagger UI is available at `/swagger-ui.html`, with the OpenAPI document at `/v3/api-docs`.
- Actuator health and info endpoints are public; authentication endpoints issue and validate JWTs.
