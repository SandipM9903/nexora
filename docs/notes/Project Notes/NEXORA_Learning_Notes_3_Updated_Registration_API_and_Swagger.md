# NEXORA Learning Notes 2

## Complete continuation: UserService, SOLID, Mockito, Custom Exceptions, Global Exception Handling, Password Security and Validation

**Project:** NEXORA\
**Service:** Identity Service\
**Stack:** Java 21, Spring Boot 4.2.0, Spring Security, Spring Data JPA,
PostgreSQL, Flyway, Jakarta Validation, JUnit 5, Mockito

> This is the consolidated second learning-notes document. It preserves
> the earlier UserService, Spring DI, SOLID, repository testing and
> Mockito topics, adds the custom exception and global
> exception-handling work, and includes the separate password-security
> learning section and custom cross-field validation.

------------------------------------------------------------------------

# Part 1. UserService and the registration use case

## 1. What does UserService do?

`UserService` coordinates the user-registration business use case:

1.  Check whether the email is already registered.
2.  Reject the registration if it already exists.
3.  Encode the raw password.
4.  Create a `User` entity using the encoded password.
5.  Save the entity through `UserRepository`.

The service coordinates the use case. The repository handles
persistence.

The email lookup is useful, but it cannot guarantee uniqueness under
concurrent requests. Two requests might both check before either saves.
The database unique constraint remains the final protection. Handling
that race is a future improvement.

### Current UserService implementation

``` java
package com.nexora.identity.user.service;

import com.nexora.identity.user.domain.User;
import com.nexora.identity.user.exception.EmailAlreadyRegisteredException;
import com.nexora.identity.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User registerUser(
            String email,
            String firstName,
            String lastName,
            String rawPassword
    ) {
        if (userRepository.findByEmail(email).isPresent()) {
            throw new EmailAlreadyRegisteredException(
                    "Email is already registered"
            );
        }

        String passwordHash = passwordEncoder.encode(rawPassword);

        User user = new User(
                email,
                firstName,
                lastName,
                passwordHash
        );

        return userRepository.save(user);
    }
}
```

### Why check duplicate email before hashing?

BCrypt is intentionally computationally expensive. If the email already
exists, there is no reason to spend time hashing the password.

``` text
Check email
  |
  +-- Exists --> Throw EmailAlreadyRegisteredException
  |
  +-- Not found --> Hash password --> Create User --> Save
```

------------------------------------------------------------------------

# Part 2. Spring IoC, Dependency Injection and object design

## 2. Inversion of Control (IoC)

Inversion of Control means the framework manages object creation and
wiring instead of application classes manually creating all their
dependencies.

Without Spring-managed injection, a class might construct its own
dependency:

``` java
UserRepository repository = new SomeUserRepositoryImplementation();
```

That tightly couples the service to a particular implementation.

With Spring, the service declares what it needs and Spring supplies it.

## 3. Dependency Injection (DI)

Dependency Injection is the technique Spring uses to provide an object
with the dependencies it needs.

``` java
private final UserRepository userRepository;

public UserService(UserRepository userRepository) {
    this.userRepository = userRepository;
}
```

Spring supplies the repository bean through the constructor.

### Why constructor injection?

-   Required dependencies are explicit.
-   The object cannot be constructed without its required dependency.
-   It supports `final` fields.
-   Unit tests can pass mock dependencies.
-   It avoids field injection.

With one constructor, Spring does not require `@Autowired` on that
constructor.

## 4. Understanding `private final`

``` java
private final UserRepository userRepository;
```

-   `private` restricts direct access to the field from outside the
    class.
-   `final` means the field reference can be assigned only once,
    normally in the constructor.

This is not allowed after construction:

``` java
userRepository = anotherRepository;
```

Calling a method on the referenced object is allowed:

``` java
userRepository.save(user);
```

### Reference reassignment vs object mutation

``` java
User user = new User(...);
user = anotherUser;
```

The variable is reassigned to refer to another object.

With a final reference:

``` java
final User user = new User(...);
```

Reassigning `user` is not allowed. However, `final` does not
automatically make the referenced object immutable. If the object
exposes methods that change its fields, its state may still be mutated.

Remember: - A final reference cannot point to a different object after
assignment. - Object mutability determines whether the object's internal
state can change.

## 5. Spring Singleton scope vs GoF Singleton

Spring beans are singleton-scoped by default. Spring creates one bean
instance per application context and shares it wherever that bean is
injected in that context. Multiple application contexts can each have
their own instance.

The GoF Singleton is a general object-creation design pattern in which
the class's design controls access to a single instance.

Because a singleton-scoped service is shared, do not store
request-specific mutable data in its instance fields. Multiple requests
may use the same service instance concurrently.

------------------------------------------------------------------------

# Part 3. SOLID principles introduced

## 6. What is SOLID?

-   S: Single Responsibility Principle
-   O: Open/Closed Principle
-   L: Liskov Substitution Principle
-   I: Interface Segregation Principle
-   D: Dependency Inversion Principle

So far, SRP and an initial practical introduction to DIP have been
covered. The remaining principles are future topics.

### Single Responsibility Principle (SRP)

A class should have one cohesive responsibility, or one main reason to
change. It does not mean a class can have only one method.

In NEXORA: - `UserService` coordinates user-related application logic. -
`UserRepository` handles persistence. - `User` represents user domain
state. - A future email service can own email delivery. - A future OTP
component can own OTP generation and verification.

`UserService` should not become responsible for registration, email
delivery, OTP generation, JWT creation and document uploads all at once.

### Dependency Inversion Principle (DIP): initial understanding

DIP encourages high-level policy code not to depend directly on
low-level implementation details. Both should depend on abstractions.

`UserService` depends on the `UserRepository` abstraction and the
`PasswordEncoder` abstraction. Spring supplies the implementations.

This is an initial practical introduction. Abstraction boundaries and
when to introduce interfaces will be studied more deeply later.

------------------------------------------------------------------------

# Part 4. Repository integration testing

## 7. UserRepositoryTest

File:
`src/test/java/com/nexora/identity/user/repository/UserRepositoryTest.java`

The current entity constructor takes four arguments because the user now
has a password hash.

``` java
@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void shouldFindUserByEmail() {
        String email = "sandip@gmail.com";

        var result = userRepository.findByEmail(email);

        assertThat(result).isEmpty();
    }

    @Test
    void shouldSaveAndFindUserByEmail() {
        User user = new User(
                "nexora.test@gmail.com",
                "Sandip",
                "Mondal",
                "$2a$12$exampleHashedPasswordForTesting"
        );

        userRepository.saveAndFlush(user);

        var result = userRepository.findByEmail(
                "nexora.test@gmail.com"
        );

        assertThat(result).isPresent();
        assertThat(result.get().getEmail())
                .isEqualTo("nexora.test@gmail.com");
        assertThat(result.get().getFirstName())
                .isEqualTo("Sandip");
        assertThat(result.get().getLastName())
                .isEqualTo("Mondal");
        assertThat(result.get().getPasswordHash())
                .isEqualTo("$2a$12$exampleHashedPasswordForTesting");
    }
}
```

The example hash string is dummy test data. It is not a real BCrypt hash
and is not used for authentication.

### Key concepts

-   `@DataJpaTest` loads a focused JPA test slice.
-   `Replace.NONE` prevents Spring Boot from replacing the configured
    datasource with an embedded database. These tests use the configured
    PostgreSQL database.
-   `@Autowired` injects the repository bean.
-   `saveAndFlush()` sends pending SQL to the database, which can
    surface constraint errors immediately.
-   These tests are transactional by default and normally roll back
    after each test.

The tests verify that an unknown email returns an empty `Optional`, and
that a saved user can be found by email with the expected fields.

------------------------------------------------------------------------

# Part 5. Mockito and UserService unit tests

## 8. What is Mockito?

Mockito is a Java mocking framework. It lets a unit test replace a
dependency with a controlled fake object called a mock.

For `UserService`, we mock `UserRepository` and `PasswordEncoder`. This
lets us test service behavior without connecting to PostgreSQL or
running BCrypt.

### Important Mockito annotations and methods

-   `@ExtendWith(MockitoExtension.class)`: integrates Mockito with JUnit
    5 and initializes Mockito annotations.
-   `@Mock`: creates a mock dependency. It does not connect to
    PostgreSQL.
-   `@InjectMocks`: creates the service under test and injects its mock
    dependencies.
-   `when(...).thenReturn(...)`: configures what a mock returns for a
    call.
-   `verify(...)`: checks that a method was called.
-   `never()`: checks that a method was not called.
-   `any(User.class)`: matches an argument compatible with `User`.
-   `assertThatThrownBy(...)`: checks that an operation throws an
    exception.
-   `ArgumentCaptor`: captures an argument passed to a mock so the test
    can inspect it.

### Arrange, Act, Assert (AAA)

1.  Arrange: prepare test data and configure mocks.
2.  Act: call the method under test.
3.  Assert: check the result and relevant interactions.

## 9. Password-aware UserServiceTest behavior

The current test needs a mocked encoder:

``` java
@Mock
private UserRepository userRepository;

@Mock
private PasswordEncoder passwordEncoder;

@InjectMocks
private UserService userService;
```

For the successful-registration test:

``` java
String rawPassword = "MyPassword@123";
String encodedPassword = "encoded-password-value";

when(userRepository.findByEmail(email))
        .thenReturn(Optional.empty());

when(passwordEncoder.encode(rawPassword))
        .thenReturn(encodedPassword);
```

Call the service with the raw password:

``` java
User result = userService.registerUser(
        email,
        firstName,
        lastName,
        rawPassword
);
```

Use `ArgumentCaptor` to inspect the entity passed to the repository:

``` java
ArgumentCaptor<User> userCaptor =
        ArgumentCaptor.forClass(User.class);

verify(userRepository).save(userCaptor.capture());

User capturedUser = userCaptor.getValue();

assertThat(capturedUser.getPasswordHash())
        .isEqualTo(encodedPassword);

assertThat(capturedUser.getPasswordHash())
        .isNotEqualTo(rawPassword);
```

This proves the service passes the encoded value into the entity rather
than the raw password.

### Duplicate email test

The duplicate-email test checks that expensive hashing and saving do not
happen if the email already exists:

``` java
verify(passwordEncoder, never()).encode(anyString());
verify(userRepository, never()).save(any(User.class));
```

Both UserServiceTest cases passed after PasswordEncoder was added.

## 10. ArgumentCaptor explained

Sometimes verifying that a method was called is not enough. A test may
need to inspect the actual object passed to that method.

``` java
ArgumentCaptor<User> userCaptor =
        ArgumentCaptor.forClass(User.class);

verify(userRepository).save(userCaptor.capture());

User capturedUser = userCaptor.getValue();
```

The test can inspect the captured object's fields. The captor captures
what the service actually passed to `save()`, independently of the value
configured as the mock's return value.

## 11. Unit tests vs integration tests

  -----------------------------------------------------------------------
  Aspect                  Unit test               Repository integration
                                                  test
  ----------------------- ----------------------- -----------------------
  Example                 `UserServiceTest`       `UserRepositoryTest`

  Main target             Service business logic  JPA repository and
                                                  persistence mapping

  Repository              Mockito mock            Real Spring Data
                                                  repository

  Database                Not required            Configured PostgreSQL

  Typical setup           `MockitoExtension`      `@DataJpaTest`

  Verifies                Decisions and           Persistence behavior
                          interactions            and mapping
  -----------------------------------------------------------------------

Both test types are useful because they answer different questions.

## 12. Debugging lesson: exception message mismatch

A test can fail when the expected message differs from the actual
message thrown by the service.

For example, if the service throws:

``` java
throw new IllegalArgumentException("Email Id already exist");
```

but the test expects:

``` java
.hasMessage("Email is already registered");
```

the message assertion fails even though the exception type is correct.
The service message and expected test message were made consistent.

------------------------------------------------------------------------

# Part 6. Custom business exception

## 13. Why create EmailAlreadyRegisteredException?

Initially, duplicate email was represented by a generic
`IllegalArgumentException`.

That is not descriptive enough for a business rule. A custom exception
gives the failure a meaningful name and allows the application to handle
it separately.

File: `user/exception/EmailAlreadyRegisteredException.java`

``` java
package com.nexora.identity.user.exception;

public class EmailAlreadyRegisteredException extends RuntimeException {

    public EmailAlreadyRegisteredException(String message) {
        super(message);
    }
}
```

### What is happening?

-   `extends RuntimeException`: this is an unchecked exception.
-   The constructor accepts a message.
-   `super(message)` passes that message to the parent exception class.
-   The message can later be read using `ex.getMessage()`.

The service throws it when the email already exists:

``` java
if (userRepository.findByEmail(email).isPresent()) {
    throw new EmailAlreadyRegisteredException(
            "Email is already registered"
    );
}
```

### Why unchecked?

Business exceptions commonly extend `RuntimeException` so callers are
not forced to declare or catch them at every layer. The application can
handle them centrally at the web boundary.

------------------------------------------------------------------------

# Part 7. Global exception handling

## 14. Why do we need a GlobalExceptionHandler?

Imagine different parts of NEXORA can throw exceptions:

-   UserService: email already registered.
-   Authentication service: invalid credentials.
-   Other services: resource not found.
-   Unexpected code or infrastructure failure: internal error.

Without centralized handling, every controller might need to write its
own `try-catch` blocks and construct error responses.

A global exception handler centralizes the translation from Java
exceptions into consistent HTTP error responses.

It does not prevent exceptions from happening. It catches selected
exceptions after they reach the web layer and turns them into an API
response.

## 15. ApiErrorResponse DTO

File: `common/dto/ApiErrorResponse.java`

The response DTO defines the standard shape of an API error.

The fields implemented for NEXORA are:

``` java
public class ApiErrorResponse {

    private final Instant timestamp;
    private final int status;
    private final String error;
    private final String message;
    private final String path;

    // Constructor and getters
}
```

Meaning of each field:

  -------------------------------------------------------------------------------
  Field                   Meaning                 Example
  ----------------------- ----------------------- -------------------------------
  `timestamp`             When the error occurred `2026-12-21T10:15:30Z`

  `status`                HTTP status code        `409`

  `error`                 HTTP reason phrase      `Conflict`

  `message`               Application-readable    `Email is already registered`
                          explanation             

  `path`                  Request URI that failed `/api/v1/auth/register`
  -------------------------------------------------------------------------------

Why use a DTO? The API returns a stable, controlled error structure
instead of exposing internal exception objects or stack traces.

## 16. GlobalExceptionHandler implementation

File: `common/exception/GlobalExceptionHandler.java`

``` java
package com.nexora.identity.common.exception;

import com.nexora.identity.common.dto.ApiErrorResponse;
import com.nexora.identity.user.exception.EmailAlreadyRegisteredException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ResponseEntity<ApiErrorResponse> handleEmailAlreadyRegistered(
            EmailAlreadyRegisteredException ex,
            HttpServletRequest request
    ) {
        ApiErrorResponse errorResponse = new ApiErrorResponse(
                Instant.now(),
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(errorResponse);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGenericException(
            Exception ex,
            HttpServletRequest request
    ) {
        ApiErrorResponse errorResponse = new ApiErrorResponse(
                Instant.now(),
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(),
                "An unexpected error occurred",
                request.getRequestURI()
        );

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorResponse);
    }
}
```

### Understand the annotations

**`@RestControllerAdvice`**

This makes the class a global controller advice. It allows Spring MVC to
apply its exception-handling methods across controllers and serialize
returned response bodies.

**`@ExceptionHandler(EmailAlreadyRegisteredException.class)`**

This method handles the specific custom exception.

**`@ExceptionHandler(Exception.class)`**

This method is a fallback for other exceptions that reach this advice
and are not handled by a more specific handler.

### Why return ResponseEntity?

`ResponseEntity` lets us control both: - The HTTP status code. - The
response body.

For duplicate email, we return HTTP `409 CONFLICT`.

For an unexpected exception, we return HTTP `500 INTERNAL SERVER ERROR`.

### Why HttpServletRequest?

It gives the handler access to details about the incoming HTTP request.
We use:

``` java
request.getRequestURI()
```

to put the failed endpoint path into the response.

### Why `Instant.now()`?

It records the time the error response is created, using an absolute
point in time.

### Why hide the generic exception message?

The generic handler returns:

``` text
An unexpected error occurred
```

It should not expose internal exception messages, SQL details, class
names or stack traces to API clients. In a production implementation,
log the actual exception internally with an appropriate logger while
returning a safe response to the client.

### Why does the specific handler win?

If `EmailAlreadyRegisteredException` is thrown, Spring chooses the
handler for that specific exception rather than the broad
`Exception.class` handler.

This is important: the generic handler is a fallback, not the preferred
handler for every exception.

## 17. Example API error responses

### Duplicate email

HTTP status: `409 Conflict`

``` json
{
  "timestamp": "2026-12-21T10:15:30Z",
  "status": 409,
  "error": "Conflict",
  "message": "Email is already registered",
  "path": "/api/v1/auth/register"
}
```

### Unexpected exception

HTTP status: `500 Internal Server Error`

``` json
{
  "timestamp": "2026-12-21T10:15:30Z",
  "status": 500,
  "error": "Internal Server Error",
  "message": "An unexpected error occurred",
  "path": "/api/v1/auth/register"
}
```

The timestamp and path above are illustrative examples.

------------------------------------------------------------------------

# Part 8. Testing global exception handling with MockMvc

## 18. Why test the exception handler?

We need to verify that when an exception is raised in a controller
request, the application returns the expected HTTP status and JSON error
body.

MockMvc allows Spring MVC request handling to be tested without starting
a real web server.

The tests implemented for NEXORA covered: - Duplicate email produces
HTTP 409 and the expected error body. - An unexpected exception produces
HTTP 500 and a safe generic message.

### Important assertions

Typical assertions include:

``` java
.andExpect(status().isConflict())
.andExpect(jsonPath("$.status").value(409))
.andExpect(jsonPath("$.message")
        .value("Email is already registered"));
```

For the generic error:

``` java
.andExpect(status().isInternalServerError())
.andExpect(jsonPath("$.status").value(500))
.andExpect(jsonPath("$.message")
        .value("An unexpected error occurred"));
```

The actual tests were created with MockMvc and both scenarios passed.

### What MockMvc is testing

The test exercises Spring MVC's exception-resolution and
response-writing behavior. It verifies more than simply calling a Java
handler method directly.

------------------------------------------------------------------------

# Part 9. Password security guide (separate learning section)

This section uses a concept-first format: understand the problem,
security rule, implementation, examples, flow and common mistakes.

## 19. Raw password vs password hash

A raw password is what the user types:

``` text
MyPassword@123
```

A password hash is the encoded output produced by a password-hashing
algorithm.

  Value              Example                 Store in database?
  ------------------ ----------------------- --------------------
  Raw password       `MyPassword@123`        No
  Password hash      BCrypt encoded string   Yes
  Confirm password   `MyPassword@123`        No

`confirmPassword` is only used to check that the user typed the same
password twice. It is not needed after validation.

## 20. Hashing is not encryption

Encryption is designed to be reversible using the correct key.

Password hashing is designed to be one-way. The application does not
decrypt a stored password hash to recover the original password. During
login, it verifies the submitted password against the stored hash.

## 21. Why BCrypt?

BCrypt is a password-hashing algorithm supported by Spring Security. It
is designed to make password guessing expensive. Its work factor
controls how much computation is required.

NEXORA currently configures BCrypt with strength 12.

### PasswordConfig.java

``` java
package com.nexora.identity.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
```

-   `@Configuration`: marks this class as a source of Spring bean
    definitions.
-   `@Bean`: tells Spring to create and manage the returned object.
-   `PasswordEncoder`: the abstraction used by application code.
-   `BCryptPasswordEncoder(12)`: the configured implementation.

## 22. Why the same password can produce different hashes

BCrypt generates a random salt as part of hashing.

``` java
String hash1 = passwordEncoder.encode("MyPassword@123");
String hash2 = passwordEncoder.encode("MyPassword@123");
```

Normally, `hash1` and `hash2` will be different. This is expected. The
salt makes each encoded result unique.

**Common mistake:** Do not encode the submitted login password again and
compare the resulting strings. A new salt normally produces a different
hash.

## 23. How login verification works

Use:

``` java
passwordEncoder.matches(rawPassword, storedPasswordHash);
```

Example:

``` java
boolean valid = passwordEncoder.matches(
        "MyPassword@123",
        storedPasswordHash
);
```

-   `true`: the submitted password matches the stored hash.
-   `false`: it does not match.

BCrypt stores the salt and work-factor information in the encoded
output. The encoder uses that information when checking the password.

  ------------------------------------------------------------------------------------
  Operation               Method                               Purpose
  ----------------------- ------------------------------------ -----------------------
  Registration            `encode(rawPassword)`                Create a password hash

  Login                   `matches(rawPassword, storedHash)`   Verify a submitted
                                                               password
  ------------------------------------------------------------------------------------

## 24. Registration password flow

``` text
Client sends registration request
              |
              v
       Raw password received
              |
              v
        Validate request
              |
              v
       Check duplicate email
              |
              v
  PasswordEncoder.encode(rawPassword)
              |
              v
  Create User with passwordHash
              |
              v
        Save User entity
              |
              v
     Database stores password_hash
```

Never log the raw password, return it in an API response, or persist it
in the database.

------------------------------------------------------------------------

# Part 10. Password database changes

## 25. Flyway V2 migration

File: `V2__add_password_hash_to_users.sql`

``` sql
ALTER TABLE users
ADD COLUMN password_hash VARCHAR(255);
```

The column was initially added as nullable because existing rows may
already exist. Before making it `NOT NULL` in a later migration, decide
how existing records should be handled. Do not invent password hashes
for existing users.

Once a Flyway migration has been applied, do not edit it to change the
schema. Add a new versioned migration instead.

## 26. User entity password field

``` java
@Column(name = "password_hash", nullable = false, length = 255)
private String passwordHash;
```

The entity stores `passwordHash`, not `password` or `confirmPassword`.

The public constructor now accepts four values:

``` java
public User(
        String email,
        String firstName,
        String lastName,
        String passwordHash
)
```

Important consistency check: the entity mapping says `nullable = false`,
while the V2 SQL shown above adds a nullable database column. The
database constraint still needs a later migration after existing data is
addressed.

------------------------------------------------------------------------

# Part 11. Testing password hashing with Mockito

## 27. Why mock PasswordEncoder?

A UserService unit test should test service behavior, not BCrypt's real
hashing computation. Mock the encoder and control its output.

``` java
@Mock
private PasswordEncoder passwordEncoder;
```

Example setup:

``` java
String rawPassword = "MyPassword@123";
String encodedPassword = "encoded-password-value";

when(passwordEncoder.encode(rawPassword))
        .thenReturn(encodedPassword);
```

Call the service with the raw password, then capture the entity passed
to the repository:

``` java
ArgumentCaptor<User> userCaptor =
        ArgumentCaptor.forClass(User.class);

verify(userRepository).save(userCaptor.capture());

User capturedUser = userCaptor.getValue();

assertThat(capturedUser.getPasswordHash())
        .isEqualTo(encodedPassword);

assertThat(capturedUser.getPasswordHash())
        .isNotEqualTo(rawPassword);
```

This proves that the service passes the encoded value into the entity
rather than the raw password.

## 28. Duplicate email test

The duplicate-email test verifies that hashing and saving do not happen
when the email already exists:

``` java
verify(passwordEncoder, never()).encode(anyString());
verify(userRepository, never()).save(any(User.class));
```

Both UserServiceTest cases passed after PasswordEncoder was added.

------------------------------------------------------------------------

# Part 12. Registration DTO and field-level validation

## 29. Why RegisterRequest is a DTO

A request DTO represents data accepted by an API. It is not the database
entity.

The registration request accepts: - email - firstName - lastName -
password - confirmPassword

The entity stores persisted user data, including `passwordHash`, but
does not need `confirmPassword`.

## 30. RegisterRequest field constraints

The DTO includes these constraints:

``` java
@NotBlank(message = "Email is required")
@Email(message = "Please provide a valid email address")
@Size(max = 320, message = "Email cannot exceed 320 characters")
private String email;

@NotBlank(message = "First name is required")
@Size(max = 100, message = "First name cannot exceed 100 characters")
private String firstName;

@NotBlank(message = "Last name is required")
@Size(max = 100, message = "Last name cannot exceed 100 characters")
private String lastName;

@NotBlank(message = "Password is required")
@Size(min = 8, max = 72,
      message = "Password must be between 8 and 72 characters")
private String password;

@NotBlank(message = "Confirm password is required")
private String confirmPassword;
```

### Field-level constraints

  Annotation    Meaning
  ------------- ---------------------------------------------------
  `@NotBlank`   Rejects null, empty, or whitespace-only text
  `@Email`      Checks email-like format
  `@Size`       Checks string length or supported collection size

These annotations declare rules. They run when validation is triggered,
for example through `@Valid` on a controller request parameter.

**BCrypt length note:** BCrypt's input limit is measured in bytes, not
Java characters. A 72-character limit does not guarantee a 72-byte
maximum for all Unicode passwords. Treat the current `@Size(max = 72)`
as a simple initial restriction, not a complete byte-limit solution.

------------------------------------------------------------------------

# Part 13. Custom cross-field password validation

## 31. Why custom validation is needed

`@NotBlank` can check whether a password is empty. `@Size` can check its
length. Neither compares `password` with `confirmPassword`.

This is cross-field validation because the rule depends on two fields in
the same object.

We created two files:

1.  `PasswordMatches.java`: declares the custom annotation.
2.  `PasswordMatchesValidator.java`: implements the comparison.

## 32. PasswordMatches.java

``` java
package com.nexora.identity.auth.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PasswordMatchesValidator.class)
public @interface PasswordMatches {

    String message() default
            "Password and confirm password do not match";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
```

### `@interface`

Java uses `@interface` to declare a custom annotation. It is different
from a normal class declaration.

### `@Target(ElementType.TYPE)`

Defines where the annotation is allowed. `TYPE` allows it on a class,
interface, enum or other Java type.

We apply it to the whole DTO because the rule compares two fields:

``` java
@PasswordMatches
public class RegisterRequest {
}
```

### `@Retention(RetentionPolicy.RUNTIME)`

Keeps the annotation metadata available at runtime. The validation
provider needs to discover the annotation while the application is
running.

### `@Constraint(validatedBy = PasswordMatchesValidator.class)`

Connects this annotation to the class that implements its validation
logic. `.class` refers to the Java class object.

### `message()`

Defines the default message when the constraint fails. It can be
overridden where the annotation is used.

### `groups()`

Allows constraints to be organized into validation groups so selected
groups can be run in different situations. NEXORA currently uses the
default empty array.

### `payload()`

Provides an extension mechanism for metadata associated with a
constraint. NEXORA currently uses the default empty array.

These three members are part of the standard structure expected by
Jakarta Bean Validation for a custom constraint.

## 33. PasswordMatchesValidator.java

``` java
package com.nexora.identity.auth.validation;

import com.nexora.identity.auth.dto.RegisterRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PasswordMatchesValidator
        implements ConstraintValidator<PasswordMatches, RegisterRequest> {

    @Override
    public boolean isValid(
            RegisterRequest request,
            ConstraintValidatorContext context
    ) {

        if (request == null) {
            return true;
        }

        if (request.getPassword() == null ||
                request.getConfirmPassword() == null) {
            return true;
        }

        return request.getPassword()
                .equals(request.getConfirmPassword());
    }
}
```

### Understanding the generic parameters

``` java
ConstraintValidator<PasswordMatches, RegisterRequest>
```

`ConstraintValidator` is a Jakarta Validation interface. Its two type
parameters mean:

-   `PasswordMatches`: the annotation being implemented.
-   `RegisterRequest`: the object type received by this validator.

In plain English: this validator implements the `PasswordMatches` rule
for `RegisterRequest` objects.

### Understanding isValid()

The validation provider calls `isValid()` when it evaluates the
constraint.

-   `true`: this constraint passes.
-   `false`: this constraint fails.

The `request` parameter is the entire DTO, so the validator can read
both password fields.

The `context` parameter allows additional control over validation,
including custom violation messages. This implementation does not need
it.

### Why return true for a null request?

This validator's responsibility is comparing two fields. If the object
is missing, there is nothing to compare. Other request-handling rules
should deal with a missing request object.

### Why return true if either password is null?

The `@NotBlank` annotations handle missing or blank password values.
This validator has one responsibility: compare the two supplied values.

### Actual comparison

``` java
return request.getPassword()
        .equals(request.getConfirmPassword());
```

  Password      Confirm password   Result
  ------------- ------------------ ---------
  `Hello@123`   `Hello@123`        `true`
  `Hello@123`   `Hello@456`        `false`
  `Hello@123`   `hello@123`        `false`
  `Hello@123`   `Hello@123`        `false`

Passwords are case-sensitive. Exact equality is required.

## 34. Apply the annotation to RegisterRequest

Add:

``` java
import com.nexora.identity.auth.validation.PasswordMatches;
```

Then annotate the class:

``` java
@PasswordMatches
public class RegisterRequest {
    // Fields, constraints, getters and setters
}
```

The annotation is placed on the class because it compares multiple
fields.

## 35. How the two files work together

The annotation does not manually call the validator. The Jakarta
Validation provider discovers the constraint and invokes its associated
validator.

The future controller will trigger request validation using `@Valid`:

``` java
@PostMapping("/register")
public ResponseEntity<?> register(
        @Valid @RequestBody RegisterRequest request
) {
    // Registration logic
}
```

Conceptual flow:

``` text
HTTP registration request
          |
          v
Spring MVC creates RegisterRequest
          |
          v
@Valid triggers Bean Validation
          |
          +--> @NotBlank / @Email / @Size
          |
          +--> @PasswordMatches
                    |
                    v
          PasswordMatchesValidator.isValid()
                    |
              Compare passwords
                 /       \
              true       false
               |           |
          Continue     Validation error
```

If validation fails, the controller method is not entered through the
normal successful request-validation path. Spring MVC raises a
validation exception that can be converted into a structured API error
response.

------------------------------------------------------------------------

# Part 14. Next tests and implementation steps

## 36. PasswordMatchesValidator test cases

These are planned tests, not yet completed.

  Scenario                   Expected result from this validator
  -------------------------- -------------------------------------------
  Both passwords match       `true`
  Passwords differ           `false`
  Different letter case      `false`
  Password is null           `true`; `@NotBlank` handles missing value
  Confirm password is null   `true`; `@NotBlank` handles missing value
  Request object is null     `true`

The null cases are deliberate. Field-presence validation and cross-field
equality validation are separate responsibilities.

## 37. Upcoming implementation steps

1.  Write unit tests for `PasswordMatchesValidator`.
2.  Review complete `RegisterRequest` validation behavior.
3.  Create a registration response DTO that never exposes the password
    hash.
4.  Refine the registration service to accept a DTO or suitable command
    object.
5.  Implement the registration controller.
6.  Configure Spring Security's filter chain deliberately. The security
    starter may secure requests by default, so registration and health
    endpoints need intentional access rules.
7.  Test the registration endpoint using MockMvc.
8.  Test the endpoint through Postman.
9.  Add consistent validation-error responses to the global exception
    handler.
10. Handle database unique-constraint violations for concurrent
    duplicate registrations.
11. Continue SOLID with OCP, LSP and ISP.
12. Continue with email verification, OTP/session verification, JWT and
    authorization.

------------------------------------------------------------------------

# Part 15. Progress checklist

## 38. Completed topics

-   [x] Implemented the `UserService` registration workflow.
-   [x] Used constructor injection.
-   [x] Learned the foundations of Spring IoC and Dependency Injection.
-   [x] Understood `private` and `final`.
-   [x] Distinguished reference reassignment from object mutation.
-   [x] Distinguished Spring singleton scope from the GoF Singleton
    pattern.
-   [x] Introduced SRP and DIP.
-   [x] Created repository integration tests.
-   [x] Created service unit tests with Mockito.
-   [x] Used `@Mock` and `@InjectMocks`.
-   [x] Used `when().thenReturn()`.
-   [x] Used `verify()` and `never()`.
-   [x] Used `ArgumentCaptor` to inspect the `User` passed to `save()`.
-   [x] Replaced generic duplicate-email failure with
    `EmailAlreadyRegisteredException`.
-   [x] Created `ApiErrorResponse`.
-   [x] Created `GlobalExceptionHandler` with a specific 409 handler and
    generic 500 handler.
-   [x] Created MockMvc tests for duplicate email and generic exception
    responses.
-   [x] Both global exception-handler test scenarios passed.
-   [x] Added `password_hash` through Flyway V2.
-   [x] Updated the User entity to store `passwordHash`.
-   [x] Added Spring Security dependency.
-   [x] Created `PasswordConfig`.
-   [x] Configured BCrypt strength 12.
-   [x] Updated UserService to inject PasswordEncoder.
-   [x] Added password hashing before saving a user.
-   [x] Updated UserServiceTest to mock PasswordEncoder.
-   [x] Tested successful registration behavior.
-   [x] Tested duplicate email prevents hashing and saving.
-   [x] Both UserServiceTest cases passed.
-   [x] Created RegisterRequest with field-level constraints.
-   [x] Created PasswordMatches annotation.
-   [x] Created PasswordMatchesValidator.
-   [x] Understood how the annotation and validator work together.

## 39. Not yet completed

-   [ ] Unit tests for `PasswordMatchesValidator`.
-   [ ] Full validation tests for RegisterRequest.
-   [ ] Registration response DTO.
-   [ ] Registration controller.
-   [ ] Deliberate Spring Security filter-chain configuration.
-   [ ] MockMvc tests for the registration endpoint.
-   [ ] Postman end-to-end registration test.
-   [ ] Validation exception mapping in GlobalExceptionHandler.
-   [ ] Database unique-constraint race-condition handling.

------------------------------------------------------------------------

# Learning rule for future sessions

Continue NEXORA one small step at a time:

1.  Understand the problem.
2.  Understand the concept and why it is needed.
3.  Review the code line by line.
4.  Implement a small piece.
5.  Write or update tests.
6.  Run tests and troubleshoot failures.
7.  Add the concepts, code and lessons learned to this same notes
    document.

Do not mark planned work as completed until it has actually been
implemented and tested.

------------------------------------------------------------------------

# Part 16. Registration API, common response contract and Swagger

This section records the implementation completed after the previous consolidated notes. All earlier sections are retained.

## 40. Registration response DTO and mapper

`RegisterResponse` is the response DTO returned after successful registration. It contains public user information: `id`, `email`, `firstName`, `lastName`, `accountStatus`, and `createdAt`. It does not expose the raw password, confirm password, or password hash.

`RegisterMapper` converts a persisted `User` entity into `RegisterResponse`. This keeps persistence entities out of the controller response.

## 41. AuthController and registration endpoint

The controller is located at `com.nexora.identity.auth.controller.AuthController`.

- Base mapping: `/api/v1/auth`
- Registration endpoint: `POST /api/v1/auth/register`
- `@RequestBody` converts incoming JSON into `RegisterRequest`.
- `@Valid` triggers DTO validation.
- The controller calls `UserService` and returns HTTP `201 Created`.

The service owns registration business logic. The controller handles HTTP request and response concerns.

## 42. Standard API response design

NEXORA introduced a shared response structure so successful and failed API operations have a predictable JSON shape.

Package: `com.nexora.identity.common.response`

Classes:
- `ApiResponse<T>.java`
- `ApiError.java`

`GlobalExceptionHandler` remains in `com.nexora.identity.common.exception`.

### ApiResponse<T>

```java
private final boolean success;
private final String message;
private final T data;
private final Instant timestamp;
private final List<ApiError> errors;
```

| Field | Purpose |
|---|---|
| `success` | Indicates whether the operation succeeded |
| `message` | Human-readable result message |
| `data` | Payload, whose type is represented by `T` |
| `timestamp` | Time at which the response was created |
| `errors` | Zero or more structured error details |

The generic parameter `T` lets one wrapper hold different payload types:

```java
ApiResponse<RegisterResponse>
ApiResponse<LoginResponse>
ApiResponse<List<UserResponse>>
```

Successful registration uses `ApiResponse<RegisterResponse>`. An error without a data payload uses `ApiResponse<Void>`.

### ApiError

`ApiError` represents one field-level or validation error:

```java
public class ApiError {
    private final String field;
    private final String message;

    public ApiError(String field, String message) {
        this.field = field;
        this.message = message;
    }

    public String getField() { return field; }
    public String getMessage() { return message; }
}
```

A validation response can contain multiple `ApiError` objects in the `errors` list.

### Why replace ApiErrorResponse?

The old `ApiErrorResponse` was designed only for errors. NEXORA moved to one common wrapper for success and failure responses. The old `ApiErrorResponse.java` was removed after `GlobalExceptionHandler` was updated to use `ApiResponse<Void>`.

The current common response shape does not include the old `status`, `error`, or `path` fields. HTTP status remains in the HTTP response itself. Request-path or machine-readable error-code metadata can be added deliberately later if needed. Do not maintain two competing response contracts.

## 43. List.of() and unmodifiable lists

`List.of()` is a static factory method available since Java 9. It creates an unmodifiable list:

```java
List<String> empty = List.of();
List<String> languages = List.of("Java", "Python");
```

The list can be read and iterated over, but cannot be changed:

```java
languages.add("JavaScript"); // UnsupportedOperationException
languages.remove("Java");    // UnsupportedOperationException
languages.set(0, "C++");     // UnsupportedOperationException
```

These statements only attempt modification. Each operation throws `UnsupportedOperationException`, so the list is not successfully changed.

For a mutable copy:

```java
List<String> mutableLanguages =
        new ArrayList<>(List.of("Java", "Python"));
mutableLanguages.add("JavaScript");
```

`List.of()` rejects null elements. It makes the list unmodifiable, not necessarily its contained objects deeply immutable.

### Why List.of() is used in ApiResponse

On success there are no errors:

```java
new ApiResponse<>(
        true,
        "User registered successfully",
        response,
        Instant.now(),
        List.of()
);
```

The JSON contains `"errors": []`. For errors without field-level details, the handler also uses an empty list. Validation failures supply a list of `ApiError` objects.

## 44. GlobalExceptionHandler with the common response contract

The updated global handler returns `ApiResponse<Void>` for errors.

| Exception | HTTP status | Response message |
|---|---:|---|
| `EmailAlreadyRegisteredException` | 409 Conflict | Business exception message |
| `MethodArgumentNotValidException` | 400 Bad Request | `Validation failed`, with field errors |
| Other handled `Exception` | 500 Internal Server Error | `An unexpected error occurred` |

Validation field errors are mapped to `ApiError` objects:

```java
List<ApiError> errors = ex.getBindingResult()
        .getFieldErrors()
        .stream()
        .map(error -> new ApiError(
                error.getField(),
                error.getDefaultMessage()
        ))
        .toList();
```

The validation response uses `success=false`, message `Validation failed`, `data=null`, the current timestamp, and the list of errors.

The generic exception response deliberately hides internal exception details and stack traces from API clients. Production logging of the actual exception should be added with a logger.

The request parameter is currently unused in these handler methods. It can be removed or used later if request-path metadata is added to the common response contract.

## 45. Successful registration JSON shape

The successful registration endpoint returns the common wrapper and HTTP `201 Created`:

```json
{
  "success": true,
  "message": "User registered successfully",
  "data": {
    "id": "generated-user-uuid",
    "email": "user@example.com",
    "firstName": "First",
    "lastName": "Last",
    "accountStatus": "PENDING_VERIFICATION",
    "createdAt": "generated-timestamp"
  },
  "timestamp": "response-timestamp",
  "errors": []
}
```

The endpoint was successfully executed through Swagger and returned the expected common response wrapper. In the observed response, `createdAt` was `null`. This remains an outstanding issue. A proposed `saveAndFlush()` change has not yet been confirmed. Investigate the entity timestamp annotations, persistence lifecycle and mapper timing, then verify the actual response.

## 46. Swagger / OpenAPI setup

Swagger UI was selected for interactive API documentation and manual endpoint execution. Automated tests using JUnit, Mockito and MockMvc are deferred to a dedicated testing phase at the end, as requested. Swagger does not replace automated tests.

The Identity Service added this Springdoc dependency to `pom.xml`:

```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>3.3.1</version>
</dependency>
```

Maven was reloaded successfully.

Swagger endpoints were explicitly permitted in `SecurityConfig`:

```java
.requestMatchers(
    "/swagger-ui/**",
    "/swagger-ui.html",
    "/v3/api-docs/**"
).permitAll()
```

| Path | Purpose |
|---|---|
| `/swagger-ui/**` | Swagger UI resources |
| `/swagger-ui.html` | Swagger UI entry point |
| `/v3/api-docs/**` | Generated OpenAPI document |

Swagger UI URL: `http://localhost:8081/swagger-ui/index.html`.

The Identity Service started successfully, Swagger UI opened, and the registration API was successfully executed through it.

## 47. Current relevant package layout

```text
com.nexora.identity
├── auth
│   ├── controller
│   │   └── AuthController.java
│   ├── dto
│   │   ├── RegisterRequest.java
│   │   └── RegisterResponse.java
│   ├── mapper
│   │   └── RegisterMapper.java
│   └── validation
│       ├── PasswordMatches.java
│       └── PasswordMatchesValidator.java
├── common
│   ├── exception
│   │   └── GlobalExceptionHandler.java
│   └── response
│       ├── ApiError.java
│       └── ApiResponse.java
├── config
│   ├── PasswordConfig.java
│   └── SecurityConfig.java
└── user
    ├── domain
    ├── exception
    ├── repository
    └── service
```

The former `ApiErrorResponse.java` is no longer part of the current response design.

------------------------------------------------------------------------

# Part 17. Updated progress and next steps

## 48. Newly completed

- [x] Implemented `RegisterResponse` and response mapper.
- [x] Implemented `AuthController`.
- [x] Exposed `POST /api/v1/auth/register`.
- [x] Triggered request validation with `@Valid`.
- [x] Configured the Spring Security filter chain.
- [x] Allowed intended public authentication endpoints.
- [x] Allowed Swagger UI and OpenAPI documentation paths.
- [x] Created `ApiResponse<T>` in `common.response`.
- [x] Created `ApiError` in `common.response`.
- [x] Updated `GlobalExceptionHandler` for duplicate email, validation and generic errors using the common response contract.
- [x] Removed the old `ApiErrorResponse` after migrating its references.
- [x] Updated registration to return `ResponseEntity<ApiResponse<RegisterResponse>>`.
- [x] Learned `List.of()`, unmodifiable lists and mutable copies.
- [x] Added Springdoc Swagger UI dependency.
- [x] Reloaded Maven successfully.
- [x] Opened Swagger UI successfully.
- [x] Manually executed registration through Swagger.
- [x] Confirmed the common success response structure is returned.

## 49. Outstanding items

- [ ] Investigate why `RegisterResponse.createdAt` was null in the observed response.
- [ ] Verify registration after correcting timestamp population.
- [ ] Manually verify invalid registration returns HTTP 400 with structured `ApiError` entries.
- [ ] Manually verify duplicate email returns HTTP 409 with the common response structure.
- [ ] Add API descriptions, tags, request examples and response documentation using OpenAPI annotations.
- [ ] Verify API Gateway routing and Swagger access through the gateway.
- [ ] Add automated unit, MVC and integration tests in the dedicated testing phase at the end.
- [ ] Handle database unique-constraint violations caused by concurrent duplicate registration requests.
- [ ] Continue Identity Service features: email verification, OTP/session verification, login, JWT, refresh tokens, authorization and password reset.

## 50. Next development direction: frontend and backend together

After the registration timestamp issue is resolved, begin the React + TypeScript frontend in the NEXORA monorepo.

Planned frontend location:

```text
frontend/
└── nexora-web/
    └── src/
        ├── components/
        ├── pages/
        ├── layouts/
        ├── services/
        ├── hooks/
        ├── contexts/
        └── routes/
```

The frontend should call backend APIs through the API Gateway rather than calling individual microservices directly.

The first frontend milestone is the registration screen integrated with the Identity Service. Continue feature by feature: confirm the API contract, implement the backend endpoint, build the corresponding frontend, integrate and manually verify the flow.

## Learning approach

Continue NEXORA one small step at a time:

1. Understand the problem and why the design is needed.
2. Explain the concept in simple terms.
3. Review the relevant code.
4. Implement a small piece.
5. Run the application and manually verify behavior while building.
6. Save automated testing for the dedicated final testing phase, as requested.
7. Add completed concepts and implementation details to this same consolidated notes document.

Do not mark planned work as completed until it has actually been implemented and verified.
