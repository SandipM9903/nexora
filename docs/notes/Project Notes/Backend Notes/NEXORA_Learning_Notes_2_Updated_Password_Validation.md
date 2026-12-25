# NEXORA Learning Notes 2

## Continuation: UserService, Password Security, DTO Validation and Custom Validation

**Project:** NEXORA\
**Service:** Identity Service\
**Stack:** Java 21, Spring Boot 4.2.0, Spring Security, Spring Data JPA,
Jakarta Validation

These notes continue from the UserService and Mockito testing stage. The
password section is deliberately written as a separate concept-first
guide, with examples, flows, code and common mistakes.

------------------------------------------------------------------------

# Part 1. Where we left off

## 1. UserService responsibilities

The registration service currently:

1.  Checks whether the email already exists.
2.  Encodes the raw password.
3.  Creates a User entity with the encoded password.
4.  Saves the entity through UserRepository.

``` java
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

### Why check email before hashing?

BCrypt is intentionally computationally expensive. If the email is
already registered, there is no reason to spend time hashing the
password.

``` text
Check email
  |
  +-- Exists --> Throw duplicate-email exception
  |
  +-- Not found --> Hash password --> Create entity --> Save
```

### Why inject PasswordEncoder?

The service depends on the `PasswordEncoder` interface rather than
constructing `BCryptPasswordEncoder` itself. Spring injects the
configured implementation through the constructor. This is dependency
injection and supports the Dependency Inversion Principle.

------------------------------------------------------------------------

# Part 2. Password security guide

This section uses a different learning format: understand the problem
first, then the security rule, implementation, examples, and tests.

## 2. Raw password vs password hash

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

## 3. Hashing is not encryption

Encryption is designed to be reversible using the correct key.

Password hashing is designed to be one-way. The application does not
decrypt a stored password hash to recover the original password. During
login, it verifies the submitted password against the stored hash.

## 4. Why BCrypt?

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
-   `PasswordEncoder`: the interface used by application code.
-   `BCryptPasswordEncoder(12)`: the configured implementation.

## 5. Why the same password can produce different hashes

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

## 6. How login verification works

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

## 7. Registration password flow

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

# Part 3. Password database changes

## 8. Flyway V2 migration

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

## 9. User entity field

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

# Part 4. Testing password hashing

## 10. Why mock PasswordEncoder?

A UserService unit test should test the service's behavior, not BCrypt's
real hashing computation. Mock the encoder and control its output.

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

This proves the service passes the encoded value into the entity.

## 11. Duplicate email test

The duplicate-email test verifies that hashing and saving do not happen
when the email already exists:

``` java
verify(passwordEncoder, never()).encode(anyString());
verify(userRepository, never()).save(any(User.class));
```

Both `UserServiceTest` cases passed after PasswordEncoder was added.

------------------------------------------------------------------------

# Part 5. Registration DTO and field-level validation

## 12. Why RegisterRequest is a DTO

A request DTO represents data accepted by an API. It is not the database
entity.

The registration request accepts: - email - firstName - lastName -
password - confirmPassword

The entity stores persisted user data, including `passwordHash`, but
does not need `confirmPassword`.

## 13. Current RegisterRequest.java

``` java
package com.nexora.identity.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RegisterRequest {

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

    // Getters and setters
}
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

# Part 6. Custom cross-field validation

## 14. Why custom validation is needed

`@NotBlank` can check whether a password is empty. `@Size` can check its
length. Neither compares the `password` field with `confirmPassword`.

This is cross-field validation because the rule depends on two fields in
the same object.

We created two files:

1.  `PasswordMatches.java`: declares the custom annotation.
2.  `PasswordMatchesValidator.java`: implements the comparison.

## 15. PasswordMatches.java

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
interface, enum, or other Java type.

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

``` java
String message() default
        "Password and confirm password do not match";
```

This is the default message when the constraint fails. It can be
overridden where the annotation is used.

### `groups()`

Allows constraints to be organized into validation groups so selected
groups can be run in different situations. NEXORA currently uses the
default empty array.

### `payload()`

Provides an extension mechanism for metadata associated with a
constraint. NEXORA currently uses the default empty array.

These three members are part of the standard structure expected for a
Jakarta Bean Validation custom constraint.

## 16. PasswordMatchesValidator.java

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

``` java
if (request == null) {
    return true;
}
```

This validator's responsibility is comparing two fields. If the object
is missing, there is nothing to compare. Other request-handling rules
should deal with a missing request object.

### Why return true if either password is null?

``` java
if (request.getPassword() == null ||
        request.getConfirmPassword() == null) {
    return true;
}
```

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

## 17. Apply the annotation to RegisterRequest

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

## 18. How the two files work together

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

# Part 7. Tests to write next

## 19. PasswordMatchesValidator test cases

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

------------------------------------------------------------------------

# Part 8. Quick revision and interview questions

## 20. Important terms

  -----------------------------------------------------------------------
  Term                                Responsibility
  ----------------------------------- -----------------------------------
  DTO                                 Represents data accepted or
                                      returned by an API

  Entity                              Represents persisted domain data

  `PasswordEncoder`                   Abstraction for password encoding
                                      and verification

  `BCryptPasswordEncoder`             BCrypt implementation

  `encode()`                          Creates a password hash

  `matches()`                         Verifies a raw password against a
                                      stored hash

  `@Constraint`                       Declares a custom Bean Validation
                                      constraint

  `ConstraintValidator`               Implements the validation rule

  `@Target(TYPE)`                     Allows an annotation on a type

  `@Retention(RUNTIME)`               Retains annotation metadata at
                                      runtime

  `@Valid`                            Triggers validation of a request
                                      object
  -----------------------------------------------------------------------

## 21. Interview questions

**Q1. Why store a password hash instead of a raw password?**\
A database leak should not immediately expose users' original passwords.
A password-hashing algorithm makes recovery computationally difficult.

**Q2. What is the difference between hashing and encryption?**\
Encryption is reversible with the correct key. Password hashing is
designed to be one-way and is verified rather than decrypted.

**Q3. Why does BCrypt produce different hashes for the same password?**\
It generates a random salt for each encoding operation.

**Q4. How do you verify a password during login?**\
Use `passwordEncoder.matches(rawPassword, storedPasswordHash)`.

**Q5. Why depend on PasswordEncoder instead of directly creating
BCryptPasswordEncoder in UserService?**\
The service depends on an abstraction, making configuration, replacement
and testing easier.

**Q6. Why is PasswordMatches a class-level annotation?**\
Because it compares multiple fields belonging to the same DTO.

**Q7. What is ConstraintValidator?**\
A Jakarta Validation interface used to implement the logic behind a
custom constraint.

**Q8. What do the generic parameters in ConstraintValidator mean?**\
The first is the annotation type. The second is the object type being
validated.

**Q9. Why does the validator return true when a password is null?**\
Missing-value validation belongs to `@NotBlank`. The custom validator
checks equality.

**Q10. What does @Valid do in a Spring MVC controller?**\
It asks Spring MVC to validate the request object using its applicable
Jakarta Bean Validation constraints.

------------------------------------------------------------------------

# Part 9. NEXORA progress

## 22. Completed

-   [x] Added `password_hash` through Flyway V2.
-   [x] Updated the User entity to store `passwordHash`.
-   [x] Updated the User constructor to accept a password hash.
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

## 23. Next steps (not yet completed)

1.  Write unit tests for `PasswordMatchesValidator`.
2.  Review the complete `RegisterRequest` validation behavior.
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

------------------------------------------------------------------------

## Learning rule for future sessions

Continue NEXORA one small step at a time:

1.  Understand the problem.
2.  Understand the concept and why it is needed.
3.  Review the code line by line.
4.  Implement a small piece.
5.  Write or update tests.
6.  Run tests and troubleshoot failures.
7.  Add the concepts, code and lessons learned to this notes document.

Do not mark planned work as completed until it has actually been
implemented and tested.
