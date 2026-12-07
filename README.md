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

## Application Profiles (HAB-83)

`application.yaml` contains the shared application name and port 8080. Spring
loads the selected profile file on top of those shared settings:

| Profile | File | Default port | Application logging | Root logging |
|---|---|---|---|---|
| local | application-local.yaml | 8080 | DEBUG | Spring Boot default (INFO) |
| dev | application-dev.yaml | 8081 | DEBUG | Spring Boot default (INFO) |
| prod | application-prod.yaml | 8080 | INFO | INFO |

No profile is activated automatically. Without a selected profile, the application
uses the shared configuration and Spring Boot's default logging levels.

Select JDK 21, then run one of these commands:

```bash
SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
SPRING_PROFILES_ACTIVE=prod ./mvnw spring-boot:run
```

Environment variables override YAML values. For example, start the dev profile
on port 9090 with application logging set to INFO:

```bash
SPRING_PROFILES_ACTIVE=dev SERVER_PORT=9090 LOGGING_LEVEL_COM_HABITFLOW_BACKEND=INFO ./mvnw spring-boot:run
```

`LOGGING_LEVEL_ROOT` overrides the root logging level. Startup logs show the active
profile and server port; stop the application with Ctrl+C before another run.

Tests use annotation property overrides (`@SpringBootTest(properties =
"server.port=0")`) for test-specific settings. The context test uses a mock web
environment, so it does not start a server; port 0 would request an available port
if a real server were started. Configuration tests verify all three profiles and
environment override precedence without launching a server.

Run the full suite with Java 21 (macOS):

```bash
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw clean test
```

Keep credentials outside committed YAML; provide them through deployment
environment variables or an external secrets manager when needed. `.env` and
`.env.*` are ignored by Git, but Spring Boot does not automatically load these
files. Export variables in the shell or configure the deployment environment.
No database credentials are required by the current application.

Learning checkpoint: Which port does the dev profile use by default? What happens
when `SERVER_PORT=9090` is supplied? Why does the application name remain available
in every profile?

## First HTTP Endpoint (HAB-84)

`GET /api/habits/progress` calculates progress from the required integer query
parameters `completed` and `total`. It uses the supplied counts rather than
loading stored habits. A dedicated `HabitProgressResponse` record defines the
external JSON contract.

With JDK 21 selected, start the application:

```bash
SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
```

From another terminal:

```bash
curl -i 'http://localhost:8080/api/habits/progress?completed=3&total=4'
```

Expected: HTTP 200, `Content-Type: application/json`, and:

```json
{"completedHabits":3,"totalHabits":4,"completionPercentage":75.0}
```

Try invalid counts:

```bash
curl -i 'http://localhost:8080/api/habits/progress?completed=5&total=4'
```

Expected: HTTP 400 and `Content-Type: application/problem+json`. The problem
response includes `status: 400` and `detail: "Completed habits must be between
zero and total habits"`. Missing or noninteger parameters also return HTTP 400
with `application/problem+json`; their details name the affected query parameter.
Use the selected profile's port or your `SERVER_PORT` override in the URL.

The request lifecycle is:

1. The embedded server receives the HTTP request and passes it to Spring MVC's
   `DispatcherServlet`.
2. Handler mapping finds the controller's GET mapping. The handler adapter binds
   query parameters to integer method arguments; missing or invalid values fail
   here before the service is called.
3. The controller calls its constructor-injected `HabitProgressService`, which
   validates counts and delegates percentage calculation to `HabitProgressCalculator`.
4. The controller maps the result to `HabitProgressResponse`. Spring's HTTP message
   converter serializes the record to JSON and sends HTTP 200.
5. The global `ApiExceptionHandler` maps invalid progress counts, missing query
   parameters and noninteger values to `ProblemDetail` responses with HTTP 400.

MockMvc tests exercise this MVC path using the real service and calculator without
starting a network server. Run them with Java 21 (macOS):

```bash
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw -Dtest=HabitProgressControllerTests test
```

Learning checkpoint: Who supplies the controller's service dependency? Where does
`completed=abc` fail? Why does `completed=5&total=4` reach the service but return 400?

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
