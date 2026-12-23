# 1. Username, password, JWT, and refresh tokens from zero

This project is a standalone API. There is no Keycloak and no browser login redirect. A client sends JSON credentials directly to this API.

## 1. The complete flow

```text
Register once:
client -> POST /api/auth/register -> BCrypt password hash -> app_users
                                  <- access token + refresh token

Login later:
client -> POST /api/auth/login -> verify username/password
                               <- access token + refresh token

Protected request:
client -> Authorization: Bearer <access token> -> verify JWT -> controller

Access token expires:
client -> POST /api/auth/refresh with refresh token
       <- new access token + new refresh token; old refresh token is revoked
```

The client can be Swagger, Postman, `curl`, a mobile app, or a future frontend. The authentication protocol remains JSON over HTTP.

## 2. Registration

Send:

```http
POST /api/auth/register
Content-Type: application/json

{"username":"alice","password":"secure-password-123"}
```

`AuthController` validates the JSON. `AuthService` normalizes the username to lowercase, hashes the password using BCrypt, inserts an `AppUser`, then issues both tokens.

The database stores something similar to:

```text
username: alice
password_hash: $2a$10$...
role: USER
```

It never stores `secure-password-123`.

## 3. Password hashing with BCrypt

Hashing is one-way. Encryption is reversible with a key; password hashing is designed for verification without recovering the original password.

BCrypt:

- generates a random salt;
- performs deliberately expensive computation;
- stores its algorithm version, cost, salt, and result in the encoded string;
- makes equal passwords normally produce different hashes;
- slows large password-guessing attacks.

During login, Spring calls BCrypt's `matches(rawPassword, storedHash)`. Do not hash the submitted password yourself and compare strings because a new salt would produce a different encoded result.

Passwords must be 12 to 72 characters, and at most 72 bytes once encoded as UTF-8. Usernames are lowercased with `Locale.ROOT` in one shared method so a Turkish-locale server cannot turn `I` into a different letter.

## 4. Login and AuthenticationManager

`POST /api/auth/login` accepts the same username/password shape.

`AuthService` creates a `UsernamePasswordAuthenticationToken` containing the submitted credentials and passes it to `AuthenticationManager`.

Spring's provider then:

1. calls `DatabaseUserDetailsService.loadUserByUsername`;
2. loads the account and stored BCrypt hash;
3. uses `PasswordEncoder.matches`;
4. returns successful authentication or throws an authentication exception.

The API always returns the generic message “Invalid username or password.” Different messages would let attackers discover registered usernames.

## 5. What is a JWT?

JWT means JSON Web Token. It is a signed string with three dot-separated sections:

```text
header.payload.signature
```

Example decoded header:

```json
{"alg":"HS256"}
```

Example decoded payload:

```json
{
  "iss": "finance-tracker",
  "sub": "the-user-uuid",
  "iat": 1791670000,
  "exp": 1791670900,
  "username": "alice",
  "role": "USER"
}
```

- `iss`: who issued the token.
- `sub`: stable user ID and finance-row owner ID.
- `iat`: issuance time.
- `exp`: expiration time.
- `username`: useful display claim.
- `role`: authorization claim.

JWT content is Base64URL encoded, not encrypted. Anyone holding it can decode the payload. Never put passwords or secrets inside it.

## 6. HS256 signing

HS256 uses one shared secret to create and verify an HMAC signature.

When issuing:

```text
header + payload + JWT_SECRET -> signature
```

When receiving:

```text
recalculate signature with JWT_SECRET
compare signatures
validate issuer and time claims
```

If an attacker changes `role` from `USER` to `ADMIN`, the signature no longer matches and Spring rejects the token.

Every API instance must share the secret. Anyone who learns it can create valid tokens, so production must keep it in a secret manager and rotate it deliberately. The local profile contains a tutorial-only value.

## 7. Access token

The access token lasts 15 minutes. Send it on protected requests:

```http
Authorization: Bearer eyJ...
```

A short lifetime limits how long a stolen access token remains useful. The API does not query `app_users` on every request; it trusts the verified claims until expiration.

Because tokens are stateless, changing a user's role does not alter already-issued access tokens. Very sensitive systems may use shorter lifetimes, a revocation strategy, or token introspection.

## 8. Refresh token

A refresh token is a long random opaque credential. “Opaque” means the client should not decode it or infer meaning from it.

This project generates 32 cryptographically random bytes and Base64URL-encodes them. It stores only the SHA-256 hash:

```text
client receives:  raw random refresh token
server stores:    SHA-256(raw token)
```

SHA-256 is suitable here because the input is already high-entropy random data. User passwords need slow BCrypt because humans choose low-entropy passwords.

The refresh token lasts 30 days but is one-use. On refresh:

1. hash the submitted token;
2. lock and find its row;
3. reject missing, expired, or revoked rows;
4. revoke the old row;
5. issue a fresh access/refresh pair;
6. commit everything in one database transaction.

A pessimistic database lock prevents two simultaneous requests from both rotating the same token successfully.

## 9. Why use both tokens?

An access token is sent frequently, so it is short-lived and quick to validate. A refresh token is sent only to the refresh endpoint and can be revoked in the database.

If access tokens lasted 30 days, stealing one would provide long access. If every API request required a session database lookup, JWT statelessness would provide less benefit. The pair balances usability and exposure.

## 10. Spring Security request flow

```text
HTTP request
 -> security filter chain
 -> bearer token extracted
 -> JwtDecoder verifies HS256 signature
 -> validators check exp/nbf/iss
 -> converter maps role=USER to ROLE_USER
 -> SecurityContext stores Authentication
 -> route rule checks ROLE_USER
 -> controller executes
```

`Authentication#getName()` returns the JWT `sub`, which is the AppUser UUID. Controllers pass it to services, and database queries use it as `owner_id`.

## 11. Authentication versus authorization

Authentication proves identity:

```text
valid username/password at login
or valid signed JWT on later requests
```

Authorization decides permission:

```java
hasRole("USER")
```

Spring's `hasRole("USER")` checks for `ROLE_USER`. `SecurityConfig` converts the token's `role: USER` claim into that authority.

A valid USER token still cannot access another user's transaction because repository queries include `ownerId`. Route roles and row ownership solve different authorization layers.

## 12. Stateless sessions

`SessionCreationPolicy.STATELESS` tells Spring not to remember login in an HTTP session. Every protected request must carry the access token.

The refresh-token rows are security credentials, not HTTP sessions. They exist so long-lived access can be rotated/revoked.

## 13. CSRF and CORS

CSRF is disabled because this API expects bearer tokens in an explicit Authorization header instead of automatically attached application cookies. If authentication later moves into cookies, revisit this decision.

CORS controls which browser origins may call the API. It does not protect against Postman, `curl`, or another server. It is separate from authentication.

## 14. Try the API

Start infrastructure and Spring Boot, then use Swagger or `curl`.

Register:

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"secure-password-123"}'
```

Copy `accessToken`, then call:

```bash
curl http://localhost:8080/api/transactions \
  -H 'Authorization: Bearer YOUR_ACCESS_TOKEN'
```

Refresh:

```bash
curl -X POST http://localhost:8080/api/auth/refresh \
  -H 'Content-Type: application/json' \
  -d '{"refreshToken":"YOUR_REFRESH_TOKEN"}'
```

Use the newly returned refresh token next time. Reusing the old one returns 401.

In Swagger, call `/api/auth/register` or `/api/auth/login`, copy `accessToken`, select **Authorize**, and paste only the token value.

## 15. HTTP failures

- `400`: validation failed, such as short password, invalid username characters, or a password over 72 UTF-8 bytes (BCrypt only uses the first 72 bytes, so longer ones are refused rather than silently truncated).
- `401`: bad credentials, invalid/expired access JWT, or invalid/replayed refresh token.
- `403`: valid JWT without the required role.
- `409`: username already exists.
- `404`: owner-scoped business row is not visible to this user.

## 16. Production improvements

This is an educational implementation. A production identity system commonly adds:

- password reset and verified email;
- login throttling and account lockout;
- multi-factor authentication;
- breached-password screening;
- secret/key rotation with multiple active verification keys;
- refresh-token family/reuse detection;
- logout/revoke-all-sessions endpoints;
- security event auditing;
- secure secret management;
- asymmetric signing when multiple independent services verify tokens.

## 17. Read the code in this order

1. `auth/AuthController.java`
2. `auth/AppUser.java`
3. `auth/AppUserRepository.java`
4. `auth/DatabaseUserDetailsService.java`
5. `auth/AuthService.java`
6. `auth/RefreshToken.java`
7. `auth/RefreshTokenRepository.java`
8. `security/SecurityConfig.java`
9. `security/OpenApiConfig.java`
10. `V2__auth.sql`
11. `FinanceTrackerIntegrationTest.java`
