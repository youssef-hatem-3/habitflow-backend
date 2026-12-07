# HAB-94 — Safe request logging and correlated API errors

Every HTTP request receives a new server-generated UUID. The response includes
`X-Correlation-Id`; a Problem Detail response also includes `correlationId` with
the same value. Client-supplied IDs are ignored. The ID is kept in SLF4J MDC
while the request is handled and removed afterward.

The request completion log contains only correlation ID, method, final HTTP
status, and elapsed milliseconds. It omits URL, query string, request and
response bodies, headers, and exception messages. Error responses contain no
stack trace. Domain 404 and 409 errors use fixed public details so callers
cannot accidentally expose sensitive text from an exception. Unexpected errors
return a generic 500 detail; framework HTTP errors retain their status with a
generic detail. The existing progress validation errors keep their 400 details.

```text
request → correlation filter (UUID, header, MDC)
        → MVC controller/service → exception advice (Problem Detail + UUID)
        → response
        → safe completion log; clear MDC
```

## Study order and exact changed files

1. `src/main/java/com/habitflow/backend/common/RequestCorrelationFilter.java`
   creates the ID, scopes MDC, sets the header and records safe request metadata.
   It runs before the existing controller and advice.
2. `src/main/java/com/habitflow/backend/common/ResourceNotFoundException.java`
   and `ResourceConflictException.java` provide narrow domain signals for the
   404 and 409 mappings that later service work can throw.
3. `src/main/java/com/habitflow/backend/common/ApiExceptionHandler.java`
   builds on HAB-93's centralized 400 handling, adds safe 404/409/500 mappings,
   and copies the filter's ID into Problem Details.
4. `src/main/resources/openapi/habitflow-v1.yaml` documents the new public
   `correlationId` property in the existing Problem schema.
5. `src/test/java/com/habitflow/backend/common/ApiErrorCorrelationTests.java`
   exercises the filter and advice together with MockMvc, including safe logs
   and absence of sensitive text. The existing progress tests remain in place.
6. `docs/api-errors.md` explains the behavior, file dependencies, and practice
   checkpoint.

Run `JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw test` and
`npx --yes @redocly/cli lint src/main/resources/openapi/habitflow-v1.yaml`.

Learning checkpoint: Where is the correlation ID created, how does the advice
read it, and why does the filter clear MDC after sending the response?
