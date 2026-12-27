# NEXORA Learning Notes 5: JWT Authentication, Spring Security and Swagger

**Date:** 27 December 2026\
**Project:** NEXORA\
**Service:** Identity Service\
**Stack:** Java 21, Spring Boot 4.2.0, Spring Security, JJWT 0.13.0,
Springdoc OpenAPI, PostgreSQL

These notes continue the earlier NEXORA Identity Service notes. They
include today's implementation, concepts discussed, questions raised,
debugging, and manual verification.

------------------------------------------------------------------------

# 1. Login and JWT authentication

## 1.1 Login flow

The user submits credentials to:

``` http
POST /api/v1/auth/login
```

The backend:

1.  Finds the user by email.
2.  Checks the submitted password against the stored BCrypt hash.
3.  Checks that the account is verified and active.
4.  Generates a signed JWT access token.
5.  Returns the token to the client.

Correct credentials return HTTP `200 OK`. Incorrect credentials return
HTTP `401 Unauthorized`.

## 1.2 What is a JWT?

JWT means JSON Web Token. It is a signed token that a client sends with
later API requests to prove its authenticated identity.

NEXORA's token contains claims such as:

-   `sub`: the user's UUID.
-   `email`: the user's email claim.
-   `iat`: issue time.
-   `exp`: expiry time.

The current access-token lifetime is configured as `900000`
milliseconds, which equals 15 minutes.

A JWT is **signed, not encrypted**. The signature allows the backend to
detect changes and verify the token's authenticity. Its payload can be
decoded, so never put passwords or sensitive private data in JWT claims.

The signing secret must stay outside source control. Never commit it or
share it.

## 1.3 How the client sends a JWT

The client sends the token in the HTTP Authorization header:

``` http
Authorization: Bearer <access-token>
```

`Bearer` identifies the authentication scheme. The token follows it.

------------------------------------------------------------------------

# 2. JwtAuthenticationFilter

## 2.1 What is a filter?

A servlet filter runs in the HTTP request-processing chain before a
request reaches its controller. NEXORA's `JwtAuthenticationFilter`
extends `OncePerRequestFilter` and checks the Authorization header.

Think of it as a security checkpoint for incoming requests.

## 2.2 No Bearer token

The filter checks:

``` java
String authorizationHeader =
        request.getHeader("Authorization");

if (authorizationHeader == null
        || !authorizationHeader.startsWith("Bearer ")) {
    filterChain.doFilter(request, response);
    return;
}
```

If there is no Bearer token, the filter continues the chain without
authenticating the request.

**Important:** Continuing the chain does not mean a protected endpoint
is accessible. Spring Security still checks the endpoint's authorization
rule. Public endpoints can continue; protected endpoints require
authentication.

## 2.3 A token is provided

The filter removes the `Bearer` prefix:

``` java
String token = authorizationHeader.substring(7);
```

Then it extracts and validates the user ID:

``` java
String userId = jwtService.extractUserId(token);
UUID.fromString(userId);
```

`extractUserId()` parses and verifies the signed JWT, including its
expiry. `UUID.fromString()` checks that the subject has the expected
UUID format.

If JWT parsing, signature validation, expiry validation, or UUID parsing
fails, the request is treated as unauthenticated.

## 2.4 Valid token: create Authentication

The filter creates:

``` java
UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(
                userId,
                null,
                Collections.emptyList()
        );
```

The arguments mean:

-   `userId`: principal identifying the current user.
-   `null`: no password is stored in this authentication object.
-   `Collections.emptyList()`: no roles or authorities are assigned yet.

The filter then stores the authentication in Spring Security's
`SecurityContext`:

``` java
SecurityContext context =
        SecurityContextHolder.createEmptyContext();

context.setAuthentication(authentication);
SecurityContextHolder.setContext(context);
```

This tells Spring Security that the current request has an authenticated
principal.

**Current limitation:** The filter currently assigns an empty
authorities list. It establishes identity, but roles and permissions are
not loaded yet. RBAC is a future step.

## 2.5 What is SecurityContext?

`SecurityContext` holds authentication information for the current
request. In NEXORA, the JWT filter places the user's UUID into the
authentication principal. A controller can access it through the
`Authentication` parameter.

This is request authentication context. It is not the same as creating a
server-side HTTP login session.

## 2.6 What does stateless authentication mean?

NEXORA configures:

``` java
.sessionManagement(session ->
        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
)
```

Stateless authentication means the server does not rely on a server-side
HTTP session to remember a user's login. The client sends its JWT with
each protected request, and the backend validates it.

It does **not** mean the application has no database or stores no state
at all. User and business data still live in the database. Refresh-token
storage and token revocation may also require server-side state later.

------------------------------------------------------------------------

# 3. AuthenticationEntryPoint and separation of responsibilities

## 3.1 Why introduce RestAuthenticationEntryPoint?

Initially, the JWT filter both validated tokens and wrote the HTTP 401
JSON response itself. We separated those responsibilities.

  -----------------------------------------------------------------------
  Class                               Responsibility
  ----------------------------------- -----------------------------------
  `JwtAuthenticationFilter`           Reads and validates the JWT and
                                      establishes authentication

  `RestAuthenticationEntryPoint`      Writes the standard HTTP 401
                                      response

  `SecurityConfig`                    Connects security components and
                                      defines access rules

  `JwtService`                        Generates and validates JWTs
  -----------------------------------------------------------------------

This applies the **Single Responsibility Principle (SRP)**: each class
has one focused responsibility.

## 3.2 What is AuthenticationEntryPoint?

`AuthenticationEntryPoint` is a Spring Security interface used when
authentication is required but the request is not authenticated.

Our `RestAuthenticationEntryPoint` implements this interface and its
`commence()` method.

The class uses Jackson's `ObjectMapper` to convert the common
`ApiResponse` Java object into JSON and write it to the HTTP response.

## 3.3 Why ObjectMapper?

`ApiResponse` is a Java object, while the API client expects JSON.
Jackson's `ObjectMapper` serializes the Java object into JSON.

The existing `ApiResponse.java` was intentionally left unchanged. We
construct responses using its existing constructor.

## 3.4 How the filter delegates an invalid token

The filter now handles JWT parsing and UUID failures like this:

``` java
catch (JwtException | IllegalArgumentException ex) {

    SecurityContextHolder.clearContext();

    authenticationEntryPoint.commence(
            request,
            response,
            new BadCredentialsException(
                    "Invalid or expired access token", ex
            )
    );

    return;
}
```

Meaning:

1.  Clear the current security context.
2.  Create a Spring Security `BadCredentialsException`.
3.  Ask the custom entry point to create the response.
4.  Stop processing the request.

The filter no longer constructs the JSON response itself.

**Important distinction:** - If no token is supplied, the filter
continues. If the endpoint is protected, Spring Security's authorization
flow invokes the configured entry point. - If an invalid token is
explicitly supplied, the filter calls the entry point directly.

------------------------------------------------------------------------

# 4. Spring annotations and dependency injection discussed

## 4.1 `@Component`, `@Configuration`, and `@Bean`

  --------------------------------------------------------------------------------
  Annotation              Meaning                 NEXORA example
  ----------------------- ----------------------- --------------------------------
  `@Component`            Marks a class for       `JwtAuthenticationFilter`,
                          Spring component        `RestAuthenticationEntryPoint`
                          scanning and management 

  `@Configuration`        Marks a class that      `SecurityConfig`,
                          declares Spring         `OpenApiConfig`
                          configuration           

  `@Bean`                 Registers the object    `securityFilterChain()`
                          returned by a method as 
                          a Spring bean           
  --------------------------------------------------------------------------------

A Spring bean is an object managed by the Spring container.

Spring's default bean scope is singleton: one instance per bean
definition per application context. This differs from the Gang of Four
Singleton design pattern, which is a programming pattern that controls
instance creation.

## 4.2 Constructor injection

The filter receives its dependencies through its constructor:

``` java
public JwtAuthenticationFilter(
        JwtService jwtService,
        RestAuthenticationEntryPoint authenticationEntryPoint
) {
    this.jwtService = jwtService;
    this.authenticationEntryPoint = authenticationEntryPoint;
}
```

The class declares what it needs, and Spring supplies the beans.
Constructor injection makes required dependencies explicit and allows
fields to be `final`.

## 4.3 Why disable FilterRegistrationBean?

The configuration includes:

``` java
@Bean
public FilterRegistrationBean<JwtAuthenticationFilter>
jwtAuthenticationFilterRegistration(
        JwtAuthenticationFilter filter
) {
    FilterRegistrationBean<JwtAuthenticationFilter> registration =
            new FilterRegistrationBean<>(filter);

    registration.setEnabled(false);

    return registration;
}
```

The JWT filter is registered in Spring Security using
`addFilterBefore()`. Disabling its separate servlet-container
registration prevents it from also being registered as a normal servlet
filter, avoiding duplicate execution through two registration paths.

------------------------------------------------------------------------

# 5. SecurityConfig and endpoint access

## 5.1 Public endpoints

NEXORA currently permits these endpoints without authentication:

  Endpoint                      Method              Access
  ----------------------------- ------------------- --------
  `/api/v1/auth/register`       POST                Public
  `/api/v1/auth/login`          POST                Public
  `/api/v1/auth/verify-email`   POST                Public
  `/swagger-ui/**`              Matching requests   Public
  `/swagger-ui.html`            Matching requests   Public
  `/v3/api-docs/**`             Matching requests   Public

The final rule is:

``` java
.anyRequest().authenticated()
```

It means all other endpoints require an authenticated user unless a more
specific rule is added before it.

The JWT filter is added before `UsernamePasswordAuthenticationFilter`:

``` java
.addFilterBefore(
        jwtAuthenticationFilter,
        UsernamePasswordAuthenticationFilter.class
);
```

## 5.2 CSRF and stateless REST APIs

The current configuration disables CSRF:

``` java
.csrf(AbstractHttpConfigurer::disable)
```

This is a common choice for an API using Authorization Bearer tokens
rather than browser-managed session cookies. If the authentication
design later uses cookies, the CSRF threat model must be reviewed
because browsers automatically attach cookies to requests.

------------------------------------------------------------------------

# 6. Login exception handling: HTTP 500 versus HTTP 401

## 6.1 The issue observed

Incorrect login credentials initially returned HTTP
`500 Internal Server Error` with the generic message:

``` json
{
  "success": false,
  "message": "An unexpected error occurred",
  "data": null,
  "timestamp": "...",
  "errors": []
}
```

But incorrect credentials are an authentication failure, not an
unexpected server error.

`LoginService` throws:

``` java
throw new InvalidCredentialsException();
```

The exception class is:

``` java
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
```

The existing `GlobalExceptionHandler` had a generic handler:

``` java
@ExceptionHandler(Exception.class)
public ResponseEntity<ApiResponse<Void>> handleGenericException(
        Exception ex
) {
    // returns HTTP 500
}
```

There was no specific handler for `InvalidCredentialsException`, so the
exception reached the generic handler.

## 6.2 The fix

A specific handler was added:

``` java
@ExceptionHandler(InvalidCredentialsException.class)
public ResponseEntity<ApiResponse<Void>> handleInvalidCredentials(
        InvalidCredentialsException ex
) {
    ApiResponse<Void> response = new ApiResponse<>(
            false,
            ex.getMessage(),
            null,
            Instant.now(),
            List.of()
    );

    return ResponseEntity
            .status(HttpStatus.UNAUTHORIZED)
            .body(response);
}
```

Now incorrect credentials return HTTP 401.

The observed response was:

``` json
{
  "success": false,
  "message": "Invalid email or password",
  "data": null,
  "timestamp": "2026-12-27T06:17:23.667116600Z",
  "errors": []
}
```

Returning the same message for an unknown email and incorrect password
helps avoid revealing whether a particular email address is registered.

## 6.3 HTTP status versus ApiResponse.success

The HTTP status belongs to the HTTP response. The `success` field
belongs to the JSON response body. They should be consistent with the
outcome.

  Outcome                     HTTP status `success`
  ------------------------- ------------- -----------
  Login successful                    200 `true`
  Invalid credentials                 401 `false`
  Registration successful             201 `true`
  Validation failed                   400 `false`
  Duplicate email                     409 `false`

`ResponseEntity.ok(response)` returns HTTP 200. It is equivalent to:

``` java
ResponseEntity.status(HttpStatus.OK).body(response)
```

------------------------------------------------------------------------

# 7. Email verification response correction

The verification controller returned HTTP 200 for both `VERIFIED` and
`ALREADY_VERIFIED`, but the original success condition was:

``` java
boolean success = result == VerificationResult.VERIFIED;
```

This made `success` false for `ALREADY_VERIFIED`, despite the HTTP 200
status.

It was corrected to:

``` java
boolean success =
        result == VerificationResult.VERIFIED
        || result == VerificationResult.ALREADY_VERIFIED;
```

The intended mapping is:

  Verification result         HTTP status `success`
  ------------------------- ------------- -----------
  `VERIFIED`                          200 `true`
  `ALREADY_VERIFIED`                  200 `true`
  `INVALID_OTP`                       400 `false`
  `SESSION_INVALID`                   400 `false`
  `MAX_ATTEMPTS_EXCEEDED`             429 `false`
  `SESSION_EXPIRED`                   410 `false`

The user made this correction and restarted the service successfully.

------------------------------------------------------------------------

# 8. Protected UserController endpoint

## 8.1 Why create a UserController?

The Identity Service had an `AuthController` for registration, email
verification and login, but no protected GET endpoint for demonstrating
JWT authentication.

A separate controller was created:

``` text
com.nexora.identity.user.controller.UserController
```

It exposes:

``` http
GET /api/v1/users/me
```

This endpoint returns the ID of the currently authenticated user.

## 8.2 The Authentication parameter

Spring Security can provide the current request's authentication object
to a controller method:

``` java
@GetMapping("/me")
public ResponseEntity<ApiResponse<String>> getCurrentUser(
        Authentication authentication
) {
    String userId = authentication.getPrincipal().toString();

    // construct and return ApiResponse
}
```

Why does `getPrincipal()` contain the UUID?

The JWT filter created the authentication object with `userId` as the
principal:

``` java
new UsernamePasswordAuthenticationToken(
        userId,
        null,
        Collections.emptyList()
);
```

The controller reads that same principal from the security context.

**Current scope:** This endpoint returns the UUID from the
authentication principal. It does not yet retrieve the full user profile
from PostgreSQL.

------------------------------------------------------------------------

# 9. Swagger Bearer authentication

## 9.1 Why configure Swagger?

The backend already validates JWT tokens, but Swagger UI needs to know
how to send them. Swagger's Authorize feature lets a developer enter a
token and have it attached to requests for secured endpoints.

This is OpenAPI documentation configuration. It does not replace or
bypass Spring Security.

## 9.2 OpenApiConfig

The configuration declares an HTTP Bearer security scheme:

``` java
package com.nexora.identity.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

import org.springframework.context.annotation.Configuration;

@Configuration
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class OpenApiConfig {
}
```

Concepts:

-   `SecurityScheme`: describes the authentication method in OpenAPI.
-   `type = HTTP`: uses an HTTP authentication scheme.
-   `scheme = bearer`: tells Swagger to use Bearer authentication.
-   `bearerFormat = JWT`: documents that the bearer token is a JWT.
-   `name = bearerAuth`: the identifier referenced by the security
    requirement.

## 9.3 Mark protected endpoints

The `UserController` is annotated:

``` java
@SecurityRequirement(name = "bearerAuth")
```

This tells Swagger that the controller's endpoints require the declared
Bearer authentication scheme.

The public `AuthController` is not marked with this requirement.

## 9.4 How to use Swagger Authorize

1.  Open `http://localhost:8081/swagger-ui/index.html`.
2.  Execute login with valid credentials.
3.  Copy `accessToken` from the login response.
4.  Click **Authorize** in Swagger.
5.  Paste the token itself into the Bearer token field.
6.  Click Authorize and close the dialog.
7.  Execute `GET /api/v1/users/me`.

Swagger constructs:

``` http
Authorization: Bearer <access-token>
```

Do not type `Bearer` yourself if the Swagger dialog is configured as
HTTP Bearer. Swagger adds the scheme prefix.

------------------------------------------------------------------------

# 10. Manual verification completed

## 10.1 Login tests

  Scenario                       Expected HTTP status Result
  ---------------------------- ---------------------- --------
  Correct email and password                      200 Passed
  Incorrect password                              401 Passed
  Unknown email                                   401 Passed

## 10.2 Protected endpoint tests

The protected endpoint was executed through Swagger after configuring
Bearer authentication.

The successful response showed:

``` json
{
  "success": true,
  "message": "Current user retrieved successfully",
  "data": "<authenticated-user-uuid>",
  "timestamp": "...",
  "errors": []
}
```

The observed HTTP status was 200. This confirmed that Swagger sent the
token and the backend exposed the authenticated principal to the
controller.

The user also confirmed that missing-token and invalid-token checks
worked as expected and returned HTTP 401.

## 10.3 Completion checklist

-   [x] Correct login credentials return HTTP 200.
-   [x] Incorrect credentials return HTTP 401.
-   [x] Unknown email uses the same generic login error message.
-   [x] `InvalidCredentialsException` has a specific global exception
    handler.
-   [x] `RestAuthenticationEntryPoint` returns a common HTTP 401
    response.
-   [x] JWT filter delegates invalid-token failures to the entry point.
-   [x] Stateless session management is configured.
-   [x] Public authentication endpoints are permitted.
-   [x] Other endpoints require authentication.
-   [x] Protected `GET /api/v1/users/me` endpoint created.
-   [x] Swagger Bearer JWT security scheme configured.
-   [x] Swagger Authorize works with the login access token.
-   [x] Valid token accesses `/api/v1/users/me`.
-   [x] Missing and invalid token scenarios return HTTP 401.
-   [x] `ALREADY_VERIFIED` returns `success = true` with HTTP 200.
-   [x] Application compiled and started after the changes.

These were manual checks. Automated tests remain deferred to the
dedicated testing phase.

------------------------------------------------------------------------

# 11. Questions discussed and answers to remember

## 11.1 Authentication versus authorization

-   **Authentication:** Who are you? Example: validating a user's JWT.
-   **Authorization:** What are you allowed to do? Example: deciding
    whether a user with the `PROJECT_MANAGER` role can create a project.

NEXORA has implemented the authentication foundation. Role- and
permission-based authorization is the next stage.

## 11.2 Does a valid JWT mean access to every API?

No. A valid JWT establishes the user's identity. Spring Security
authorization rules and, later, roles and permissions determine which
operations the user can perform.

## 11.3 Does no token mean the filter rejects the request?

No. The current filter continues the chain when there is no Bearer
token. Spring Security subsequently checks whether the endpoint is
public or protected.

## 11.4 Why does an invalid token return 401 instead of 500?

An invalid or expired token is an authentication failure, not an
unexpected server failure. It should return HTTP 401.

## 11.5 Why do we need both GlobalExceptionHandler and AuthenticationEntryPoint?

They handle failures at different stages:

-   `GlobalExceptionHandler` handles application exceptions such as
    invalid login credentials, duplicate registration and validation
    errors.
-   `AuthenticationEntryPoint` handles authentication failures in the
    Spring Security flow, such as an unauthenticated request to a
    protected endpoint.

## 11.6 Why is Swagger authentication configuration separate from backend security?

OpenAPI configuration tells Swagger how to document and send the token.
Spring Security and the JWT filter still validate the token on the
server. Swagger configuration alone does not secure an API.

## 11.7 Is the JWT access token the same as the email-verification session token?

No.

-   The email-verification session token is a temporary credential used
    with the OTP to verify an email address.
-   The JWT access token is issued after successful login and is used to
    authenticate API requests.

They have different purposes.

------------------------------------------------------------------------

# 12. Next implementation roadmap

The JWT authentication foundation is complete. Recommended next steps:

1.  **RBAC:** Add roles and permissions and enforce authorization rules.
2.  **Real user profile endpoint:** Retrieve the authenticated user's
    profile from PostgreSQL instead of returning only the UUID.
3.  **Refresh tokens:** Add refresh-token storage, rotation and reuse
    detection.
4.  **Logout and revocation:** Define how tokens are invalidated before
    their natural expiry.
5.  **Account protection:** Add login attempt limits, account locking
    and safe recovery behavior.
6.  **Security hardening:** Review token handling, key rotation, error
    responses, audit events and abuse protection.
7.  **Automated tests:** Add unit, MVC and integration tests during the
    dedicated testing phase.

## Learning approach for future steps

Continue NEXORA in small increments:

1.  Explain the concept in simple terms.
2.  Explain why it is needed and where it belongs.
3.  Review the relevant existing code.
4.  Implement one focused change.
5.  Explain the execution flow.
6.  Ask for compilation/startup confirmation before proceeding.
7.  Use manual verification while building; keep automated tests for the
    planned final testing phase.

Do not mark a feature complete until it has been implemented and
verified.
