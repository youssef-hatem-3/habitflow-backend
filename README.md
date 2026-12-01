# HabitFlow Backend

REST API backend for the HabitFlow mobile application.

## Technology Stack

- Java 21
- Spring Boot 4.2.0
- Maven Wrapper
- Spring Web MVC
- Jakarta Bean Validation
- Lombok
- PostgreSQL (planned)

## Getting Started

### Prerequisites

- JDK 21
- Git

### Verify Environment

```bash
java -version
javac -version
./mvnw -version
```

### Run Tests

```bash
./mvnw clean test
```

### Run Application

```bash
./mvnw spring-boot:run
```

Default server address: http://localhost:8080

### Build Application

```bash
./mvnw clean package
```

## Architecture

The application follows a modular monolith architecture with feature-based package organization.

Each business feature owns its related controllers, services, repositories, entities, and DTOs as needed.

### Planned Feature Modules

| Module | Responsibility |
|---|---|
| user | User profiles and preferences |
| onboarding | Application entry state |
| plan | Monthly plan management |
| habit | Habit management |
| completion | Daily habit completions |
| analytics | Statistics and progress tracking |
| common | Shared exceptions and utilities |
| config | Application-wide configuration |

Modules are introduced incrementally as their features are implemented.

### Dependency Direction

```text
Controller → Service → Repository → Database
```

### Architecture Rules

- Controllers handle HTTP requests and responses.
- Services implement business logic.
- Repositories handle data persistence.
- Features communicate through defined service or module APIs.
- Avoid circular dependencies between modules.
- Keep shared code independent of business-specific modules.
- Introduce abstractions only when necessary.

## Testing

Automated tests are implemented alongside each feature.

## Project Status

Currently under development.
