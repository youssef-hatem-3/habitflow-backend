# HAB-95 — Mobile authentication and identity mapping design

HAB-95 defines the authentication boundary before implementation. It adds no
security filter, login endpoint, schema migration, or mobile SDK. The v1 API in
`src/main/resources/openapi/habitflow-v1.yaml` is a contract for future handlers;
the existing `GET /api/habits/progress` remains a separate live endpoint.

## Decision and study order

Use Auth0 Universal Login with hosted email/password sign-in for the first iOS
and Android release. Register one public Native application for both platforms
and a separate HabitFlow API audience. The mobile application uses Authorization
Code Flow with PKCE in the system browser, with registered platform callback
URLs, `state`, and an OIDC `nonce`. It has no client secret. Auth0's React Native
SDK supports the native flow and secure credential storage. Social sign-in can
be considered later, but enabling a social connection alone does not link an
existing email/password account.

Read these sources in dependency order:

1. The mobile app entry and login path, once the frontend repository is
   available, to locate navigation, API calls, and credential storage. That
   repository is not present in this backend workspace, so this document does
   not claim exact frontend file paths.
2. `src/main/java/com/habitflow/backend/user/entity/UserEntity.java`,
   `src/main/java/com/habitflow/backend/user/repository/UserRepository.java`,
   and `src/main/resources/db/migration/V1__create_initial_schema.sql` to see
   the internal UUID, subject lookup, and unique `auth_subject` constraint.
3. The plan, habit, and completion repositories, then
   `src/main/resources/openapi/habitflow-v1.yaml`, to see user-scoped queries
   and the bearer-protected external API contract.
4. Auth0's native flow and token lifecycle, then Spring Security's JWT resource
   server, to connect token issuance to API validation.
5. This file, `docs/mobile-authentication.md`, is the **only file changed by
   HAB-95**. It records the decisions needed for later implementation.

Auth0 offers a direct React Native SDK and custom API audience. Cognito and
Supabase Auth can also support a mobile OIDC flow, but would add setup without
improving the existing Spring API's identity mapping. Provider pricing and
limits must be checked again before launch.

## Request and token flow

```text
Mobile app → system browser → Auth0 Universal Login
Mobile app ← registered callback with one-time authorization code
Mobile app → Auth0 token endpoint (code + PKCE verifier)
Mobile app → HabitFlow API (Authorization: Bearer <access token>)
HabitFlow API → validated sub → users.auth_subject → users.id (UUID)
```

The app requests an **access token for the HabitFlow API audience**. Only that
token is sent to HabitFlow over HTTPS. The ID token describes the login to the
app; it is not an API credential. A rotating refresh token obtains replacement
tokens from Auth0 and is never sent to HabitFlow. The SDK's credentials manager
stores credentials in iOS Keychain or encrypted Android storage and renews them
before API requests. Failed renewal after expiry or revocation clears local
credentials and requires interactive login.

For the later backend implementation, use Spring Security's JWT resource server
and Auth0's issuer discovery/JWKS. Configure the **exact HTTPS issuer** from the
Auth0 tenant and the **exact HabitFlow API identifier** as audience. Validate
the signature with the configured asymmetric signing algorithm, `iss`, `aud`,
`exp`, `nbf`, a nonblank user `sub`, and the approved Native client ID. Auth0's
default access-token profile carries that client ID in `azp`; its RFC 9068
profile uses `client_id`. Select one profile for the tenant and validate that
claim explicitly so a machine-to-machine token cannot provision a mobile user.
Do not implement custom JWT cryptography or accept an ID token as a bearer token.

Proposed Auth0 token settings are a 15-minute access-token lifetime and rotating
refresh tokens with 30-day inactivity and 90-day absolute limits. Confirm the
available Auth0 settings and these values before deployment. On logout, revoke
the refresh token when available, clear local credentials and in-memory user
data, and clear the Auth0 browser session. An issued access token may remain
usable until its expiry.

## Identity and authorization

After token validation, resolve `sub` with
`UserRepository.findByAuthSubject`. If the subject is absent, create a
`UserEntity` with a backend-generated UUID and that subject in a transaction.
On later requests, reuse the same UUID. If two first requests race, the unique
constraint allows only one insert; after the losing transaction rolls back,
look up the winning row in a fresh transaction. Never match by email or accept
a client-provided UUID as the authenticated identity.

Pass the resolved UUID into application services. Reads use the existing
`...ByUserId` repository methods. Writes check ownership of the target and
parent records inside the service transaction before changing them. Inherited
JPA `findById`, `save`, and `delete` methods are unscoped and do not establish
authorization. Controllers remain thin and return DTOs, not entities.

Return 401 for a missing, invalid, or expired access token; 403 for a valid
identity that lacks a required permission; and 404 for an object the signed-in
user cannot access, without disclosing whether another user owns it. The
existing `ResourceNotFoundException` and `ApiExceptionHandler` cover the
domain-level 404 response. Authentication and authorization responses will be
implemented with the security layer in a later ticket.

The mapping assumes one trusted issuer and one Auth0 user subject per HabitFlow
user. A new social connection can produce a different `sub`. Preserving the
same HabitFlow UUID across email and social sign-in needs a deliberate Auth0
account-linking flow with proof of ownership and a stable primary subject;
matching equal email addresses is insufficient. A second issuer or account
merge would require an explicit identity-mapping change.

## Configuration and verification

Before implementation, create the Auth0 tenant and record its exact issuer,
Native client ID, API identifier, allowed iOS/Android callback and logout URLs,
and deployment environments. Keep deployment-specific values in environment
configuration and never commit credentials. The mobile bundle ID and Android
package name are required to finish callback registration.

HAB-95 is a design-only change. Reproduce the repository evidence with:

```bash
rg -n 'auth_subject|findByAuthSubject|findAllByUserId|bearerAuth' src/main
./mvnw test
```

The later security implementation should test valid and invalid signatures and
claims; missing tokens; first, repeat, and concurrent user resolution; and
cross-user reads and writes. A valid token for another client must not create
a HabitFlow user.

Learning checkpoint: Why does the backend map a validated access token's `sub`
to an internal UUID? Why can neither an ID token nor an email address replace
that mapping?

## References

- [HAB-95 acceptance criteria](https://youssefhatemprojects.atlassian.net/browse/HAB-95)
- [Auth0 React Native SDK](https://github.com/auth0/react-native-auth0)
- [Auth0 Universal Login](https://auth0.com/docs/authenticate/login/auth0-universal-login)
- [Auth0 account linking](https://auth0.com/docs/manage-users/user-accounts/user-account-linking/link-user-accounts)
- [Auth0 access-token client claim](https://support.auth0.com/center/s/article/receive-the-client-id-claim-instead-of-the-azp-claim-in-an-auth0-access-token)
- [Spring Security JWT resource server](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
