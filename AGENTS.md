# HabitFlow Backend — Agent Instructions

## Technology

- Java 21
- Spring Boot
- Maven Wrapper
- Modular monolith architecture
- Feature-based package organization

## Architecture Rules

- Keep business features independent where possible.
- Follow Controller → Service → Repository dependency direction.
- Keep business logic inside services or appropriate domain classes.
- Keep controllers thin.
- Keep persistence logic inside repositories.
- Prefer constructor injection.
- Avoid field injection.
- Avoid circular dependencies.
- Use DTOs for external API contracts.
- Do not expose persistence entities directly through REST endpoints.
- Avoid unnecessary abstractions and premature optimization.

## Implementation Rules

- Inspect existing code before making changes.
- Follow the approved Jira ticket scope.
- Follow the implementation plan provided by the developer.
- Do not introduce unrelated changes.
- Do not add dependencies without justification.
- Do not change architectural decisions without approval.
- Preserve existing behavior unless explicitly requested.
- Never commit secrets or credentials.

## Testing Rules

- Add relevant automated tests with each feature.
- Run Maven tests after implementation.
- Do not remove or disable failing tests to make builds pass.

## Completion Report

After implementation, provide:

1. Summary of changes.
2. Exact paths of created and modified files.
3. Tests added or updated.
4. Commands executed and their results.
5. Assumptions, limitations, and outstanding issues.