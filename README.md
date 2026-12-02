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

### Spring Beans and Constructor Injection (HAB-82)

Spring's `ApplicationContext` is the container that creates and manages application
objects, called beans, and connects their dependencies. `@SpringBootApplication`
on `HabitflowBackendApplication` enables component scanning starting at
`com.habitflow.backend`, including its subpackages.

In the `habit` package, scanning discovers `HabitProgressCalculator` through
`@Component` and `HabitProgressService` through `@Service` (a specialized component
annotation). Spring creates the calculator and passes it to the service's
constructor. The service stores it in a `private final` field. Because the service
has exactly one constructor, it needs no `@Autowired` annotation.

`HabitProgressService.summarize(3, 4)` returns a `ProgressSummary` with 3 completed
habits, 4 total habits, and `75.0` percent completion. Percentages are unrounded
`double` values. A total of zero or less, a negative completed count, or a completed
count greater than the total throws `IllegalArgumentException`.

The unit tests create the service and calculator directly using `new`, without
starting Spring. The application context test uses a constructor annotated with
`@Autowired` so Spring can supply the service to the JUnit test instance. Calling
the service there verifies both component discovery and dependency wiring.

Run the example tests with Java 21 selected (on macOS):

```bash
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw -Dtest=HabitProgressServiceTests,HabitflowBackendApplicationTests test
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw clean test
```

Expected: all tests pass, including the assertion that 3 of 4 habits gives 75%.
On other platforms, select JDK 21 using `JAVA_HOME` before running Maven.

Learning checkpoint: Who creates the calculator when Spring starts? Why are both
classes discovered? How can the unit test call the service without an
`ApplicationContext`? Explain how moving the service outside the scanned package
would affect the context test.

## Project Status

Currently under development.
