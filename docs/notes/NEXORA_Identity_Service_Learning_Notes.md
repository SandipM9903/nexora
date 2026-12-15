# NEXORA Identity Service: Learning Notes

## 1. Project overview

NEXORA is an enterprise Project & Workforce Management Platform being
built using a microservices architecture.

The current service being developed is the **Identity Service**. Its
responsibility includes user identity and authentication-related
capabilities. The work completed so far focuses on the user domain and
its persistence layer.

### Current development environment

-   IDE: IntelliJ IDEA
-   Build tool: Maven
-   Java: 21
-   Spring Boot: 4.2.0
-   Spring Cloud: 2026.0.0
-   Database: PostgreSQL 17
-   Database migration tool: Flyway
-   ORM / persistence: Hibernate through Spring Data JPA
-   Service discovery: Eureka

> Version note: These are the versions used in the current project setup
> during this learning work.

------------------------------------------------------------------------

## 2. NEXORA repository and microservices structure

The repository uses a monorepo layout. The services live in one Git
repository, while each service has its own Maven project and can be
built and deployed independently.

The root structure established so far:

``` text
nexora/
├── services/
│   ├── api-gateway/
│   ├── discovery-server/
│   └── identity-service/
├── infrastructure/
├── docs/
│   ├── architecture/
│   ├── adr/
│   └── api-contracts/
├── scripts/
├── README.md
└── .gitignore
```

### Important architecture decisions

-   NEXORA uses microservices from the beginning.
-   Each service owns its data and database schema.
-   One service should not directly access another service's database.
-   Services communicate through APIs for synchronous operations and
    will use Kafka for asynchronous events as the project grows.
-   The API Gateway is the entry point for client requests.
-   Eureka provides service registration and discovery.
-   Each service should enforce its own authorization and tenant access
    rules. A gateway alone is not a security boundary.

### Monorepo meaning

A **monorepo** is one repository containing multiple projects or
services.

It does not mean all services are one application. For NEXORA, the
Identity Service, API Gateway, and Discovery Server remain separate
Maven applications.

------------------------------------------------------------------------

## 3. Discovery Server (Eureka)

The Discovery Server has been created under:

``` text
services/discovery-server/
```

Its purpose is to maintain a registry of service instances.

The Identity Service registers itself with Eureka. The API Gateway can
then discover the Identity Service using its service ID rather than
relying on a fixed host and port.

### Important distinction

-   **Eureka:** Service registry. It tracks registered service
    instances.
-   **Spring Cloud LoadBalancer:** Resolves a logical service name such
    as `lb://NEXORA-IDENTITY-SERVICE` to an available instance.
-   **API Gateway:** Routes incoming requests to the selected service.

Eureka itself is not the load balancer.

The Discovery Server dashboard is available locally at:

``` text
http://localhost:8761
```

Its health endpoint is:

``` text
http://localhost:8761/actuator/health
```

------------------------------------------------------------------------

## 4. API Gateway

The API Gateway has been created under:

``` text
services/api-gateway/
```

It listens on port `8080` and has a route for Identity Service requests.

The configured route uses the logical service URI:

``` yaml
uri: lb://NEXORA-IDENTITY-SERVICE
```

The route predicate currently matches:

``` text
/api/v1/auth/**
```

The gateway uses Eureka service discovery to resolve the service ID.

> Keep the Gateway dependency and configuration aligned. The project
> configuration has previously shown both WebMVC and WebFlux Gateway
> references. If Gateway behavior is changed or troubleshooting is
> needed, verify the actual starter dependency and matching
> configuration namespace together.

------------------------------------------------------------------------

## 5. Identity Service structure

The Identity Service is located at:

``` text
services/identity-service/
```

The current feature-oriented package structure is:

``` text
identity-service/
└── src/
    ├── main/
    │   ├── java/
    │   │   └── com/nexora/identity/
    │   │       ├── IdentityServiceApplication.java
    │   │       ├── auth/
    │   │       │   └── controller/
    │   │       │       └── AuthController.java
    │   │       ├── user/
    │   │       │   ├── domain/
    │   │       │   │   ├── User.java
    │   │       │   │   └── AccountStatus.java
    │   │       │   ├── dto/
    │   │       │   ├── repository/
    │   │       │   │   └── UserRepository.java
    │   │       │   └── service/
    │   │       └── common/
    │   └── resources/
    │       ├── db/
    │       │   └── migration/
    │       │       └── V1__create_users_table.sql
    │       └── application.yml
    └── test/
        └── java/
            └── com/nexora/identity/
                └── user/
                    └── repository/
                        └── UserRepositoryTest.java
```

### Why organize by feature?

Packages such as `user` and `auth` group code by business capability.

For example:

-   `user.domain`: User entity and related domain types.
-   `user.repository`: Database access for users.
-   `user.service`: User-related business logic.
-   `user.dto`: API request and response objects.
-   `auth`: Authentication-related code.
-   `common`: Components genuinely shared across features.

Create packages and classes when they are needed. Empty future packages
do not need to be created in advance.

------------------------------------------------------------------------

## 6. PostgreSQL role and database

The Identity Service uses its own PostgreSQL database:

``` text
Database: nexora_identity
Role:     nexora_identity_user
```

A PostgreSQL **role** is a database identity used for login and
permissions. A **database** is the database in which the service stores
its data. They are different things.

The service should connect using the dedicated role rather than a
PostgreSQL superuser.

The connection properties use environment variables for credentials:

``` yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/nexora_identity
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
```

For the local run configuration, set:

``` text
DB_USERNAME=nexora_identity_user
DB_PASSWORD=<the password assigned to that PostgreSQL role>
```

Do not commit real database passwords or cloud credentials to Git.

------------------------------------------------------------------------

## 7. Flyway database migrations

Flyway manages database schema changes through versioned SQL files.

The first migration is:

``` text
src/main/resources/db/migration/V1__create_users_table.sql
```

Its purpose is to create the `users` table.

The migration created these columns:

  Column             Type             Purpose
  ------------------ ---------------- ---------------------------------
  `id`               `UUID`           Primary key
  `email`            `VARCHAR(320)`   User email, unique and required
  `first_name`       `VARCHAR(100)`   Required first name
  `last_name`        `VARCHAR(100)`   Required last name
  `email_verified`   `BOOLEAN`        Whether email is verified
  `account_status`   `VARCHAR(30)`    User account status
  `created_at`       `TIMESTAMPTZ`    Creation timestamp
  `updated_at`       `TIMESTAMPTZ`    Last update timestamp

The account status column has a database check constraint allowing:

-   `PENDING_VERIFICATION`
-   `ACTIVE`
-   `SUSPENDED`
-   `LOCKED`

### Flyway rules learned

-   Flyway tracks applied migrations in `flyway_schema_history`.
-   The first migration was applied successfully.
-   Once a migration has been applied to a database, do not edit it to
    make a new schema change.
-   Add a new migration instead, for example `V2__add_user_phone.sql`.

Flyway owns schema changes in this project. Hibernate should not be used
to automatically create or update production schema.

------------------------------------------------------------------------

## 8. AccountStatus enum

The enum represents the allowed user account states:

``` java
package com.nexora.identity.user.domain;

public enum AccountStatus {
    PENDING_VERIFICATION,
    ACTIVE,
    SUSPENDED,
    LOCKED
}
```

In the `User` entity, it is mapped using:

``` java
@Enumerated(EnumType.STRING)
```

This stores the enum name as text in the database.

Using `EnumType.STRING` avoids storing the enum's numeric position.
Numeric positions can become dangerous if enum constants are reordered.

------------------------------------------------------------------------

## 9. User JPA entity

The `User` class maps Java objects to rows in the PostgreSQL `users`
table.

Important annotations:

  ---------------------------------------------------------------------------------------
  Annotation                                          Meaning
  --------------------------------------------------- -----------------------------------
  `@Entity`                                           Marks the class as a JPA entity

  `@Table(name = "users")`                            Maps the entity to the `users`
                                                      table

  `@Id`                                               Marks the primary key

  `@GeneratedValue(strategy = GenerationType.UUID)`   Generates a UUID identifier

  `@Column`                                           Configures a field-to-column
                                                      mapping

  `@Enumerated(EnumType.STRING)`                      Stores enum names as strings

  `@CreationTimestamp`                                Hibernate sets the creation
                                                      timestamp

  `@UpdateTimestamp`                                  Hibernate updates the modification
                                                      timestamp
  ---------------------------------------------------------------------------------------

The entity uses `UUID` for its ID and `Instant` for timestamps.

### Why `Instant`?

`Instant` represents a point on the UTC timeline. It is a suitable Java
type for timestamps such as record creation and update times.

### Why do we have a protected no-argument constructor?

JPA requires an entity to have a public or protected no-argument
constructor.

Hibernate uses it when it loads an entity from the database.
Conceptually:

1.  Hibernate creates the entity instance.
2.  Hibernate reads the row's column values.
3.  Hibernate populates the entity's mapped fields.
4.  Hibernate returns the populated entity to the application.

The no-argument constructor does not insert a database row. It only
allows the entity instance to be created in memory.

### Why `protected` instead of `public`?

Both `public` and `protected` no-argument constructors are valid for
JPA.

-   `public` allows any class to call the constructor directly.
-   `protected` restricts ordinary direct calls from unrelated classes
    in other packages.
-   Hibernate can use the protected constructor through its persistence
    mechanisms, including reflection.

`protected` is commonly chosen to avoid exposing empty entity
construction to all application code. It is not a null-validation
mechanism or a security boundary.

### Why also have a public parameterized constructor?

The project now has a public constructor that accepts the required user
details:

``` java
public User(String email, String firstName, String lastName) {

    if (email == null || email.isBlank()) {
        throw new IllegalArgumentException("Email cannot be empty");
    }

    if (firstName == null || firstName.isBlank()) {
        throw new IllegalArgumentException("First name cannot be empty");
    }

    if (lastName == null || lastName.isBlank()) {
        throw new IllegalArgumentException("Last name cannot be empty");
    }

    this.email = email;
    this.firstName = firstName;
    this.lastName = lastName;
}
```

This constructor is used by application code to create a new user with
the required values.

The two construction paths are different:

**Creating a new user in application code:**

``` java
User user = new User(
    "sandip@example.com",
    "Sandip",
    "Mondal"
);
```

**Loading an existing user:**

``` java
userRepository.findByEmail("sandip@example.com");
```

In the second case, Hibernate creates and populates the entity.

The constructor checks are basic domain safeguards. API-level validation
will also be added later using validation annotations on request DTOs.
Database constraints remain important because they protect stored data
regardless of which application path writes it.

------------------------------------------------------------------------

## 10. Spring Data JPA and UserRepository

The repository is located at:

``` text
com.nexora.identity.user.repository.UserRepository
```

Its implementation:

``` java
package com.nexora.identity.user.repository;

import com.nexora.identity.user.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

}
```

### What does `JpaRepository<User, UUID>` mean?

-   `User` is the entity managed by this repository.
-   `UUID` is the Java type of the entity's primary key.

By extending `JpaRepository`, the interface receives common persistence
operations without manually implementing them.

Examples:

  -----------------------------------------------------------------------
  Method                              Purpose
  ----------------------------------- -----------------------------------
  `save(user)`                        Saves or updates an entity

  `saveAndFlush(user)`                Saves and flushes pending changes
                                      to the database

  `findById(id)`                      Finds an entity by primary key

  `findAll()`                         Retrieves all entities

  `deleteById(id)`                    Deletes an entity by ID

  `existsById(id)`                    Checks whether an ID exists
  -----------------------------------------------------------------------

### How does `findByEmail()` work?

Spring Data JPA derives a query from the repository method name.

``` java
Optional<User> findByEmail(String email);
```

It recognizes:

-   `findBy`: retrieve a record.
-   `Email`: use the `email` property of the `User` entity.

Conceptually, the query is similar to:

``` sql
SELECT *
FROM users
WHERE email = ?;
```

The `?` represents the email value supplied to the method. Spring Data
JPA generates the query implementation.

### Why return `Optional<User>`?

A search may find a matching user, or it may find nothing.

`Optional<User>` represents both outcomes:

-   A matching user: `Optional` contains a `User`.
-   No matching user: `Optional.empty()`.

Example:

``` java
var result = userRepository.findByEmail("unknown@example.com");

if (result.isPresent()) {
    System.out.println("User found");
} else {
    System.out.println("User not found");
}
```

This makes the absence of a result explicit instead of returning `null`.

------------------------------------------------------------------------

## 11. Testing the repository with `@DataJpaTest`

The test class is located at:

``` text
src/test/java/com/nexora/identity/user/repository/UserRepositoryTest.java
```

The current test uses:

``` java
@DataJpaTest
@AutoConfigureTestDatabase(
    replace = AutoConfigureTestDatabase.Replace.NONE
)
```

### What does `@DataJpaTest` do?

It starts a focused Spring test context for JPA-related components, such
as:

-   Entity mappings
-   Repository interfaces
-   JPA configuration

It is narrower than starting the entire application with
`@SpringBootTest`.

### Why `Replace.NONE`?

By default, a JPA test may try to replace the configured database with
an embedded test database.

`Replace.NONE` tells Spring Boot not to replace the configured database.
In our test setup, this means the test uses the configured PostgreSQL
database.

### Why do tests roll back?

`@DataJpaTest` runs each test inside a transaction and rolls the
transaction back after the test.

This prevents test records from remaining in the database after the test
completes, provided the operations participate in the test-managed
transaction.

------------------------------------------------------------------------

## 12. Current repository integration tests

The test class currently contains two passing tests.

### Test 1: User not found

``` java
@Test
void shouldFindUserByEmail() {

    String email = "sandip@gmail.com";

    var result = userRepository.findByEmail(email);

    assertThat(result).isEmpty();
}
```

What it verifies:

-   Searching for an email that is not present returns an empty
    `Optional`.

### Test 2: Save and retrieve a user

``` java
@Test
void shouldSaveAndFindUserByEmail() {

    // Arrange: Create a new user
    User user = new User(
            "nexora.test@gmail.com",
            "Sandip",
            "Mondal"
    );

    // Act: Save the user in PostgreSQL
    userRepository.saveAndFlush(user);

    // Retrieve the saved user using email
    var result = userRepository.findByEmail("nexora.test@gmail.com");

    // Assert: Verify the retrieved user
    assertThat(result).isPresent();

    assertThat(result.get().getEmail())
            .isEqualTo("nexora.test@gmail.com");

    assertThat(result.get().getFirstName())
            .isEqualTo("Sandip");

    assertThat(result.get().getLastName())
            .isEqualTo("Mondal");
}
```

### Understand Arrange, Act, Assert

This is a common test structure:

1.  **Arrange:** Prepare the data and objects required by the test.
2.  **Act:** Execute the operation being tested.
3.  **Assert:** Verify that the result matches the expected behavior.

### Why use `saveAndFlush()` here?

`save()` registers the entity for persistence. `saveAndFlush()` also
asks Hibernate to flush pending changes to the database immediately.

This is useful in a test because database constraints and SQL errors can
surface at the flush point rather than later.

### Current test result

Both repository tests have been run successfully and passed.

This confirms that the test context can load, the repository can be
injected, the entity can be persisted, and the email lookup can retrieve
the saved user from PostgreSQL.

------------------------------------------------------------------------

## 13. Current Maven dependencies

The Identity Service POM includes these main dependencies:

  ----------------------------------------------------------------------------------
  Dependency                                     Purpose
  ---------------------------------------------- -----------------------------------
  `spring-boot-starter-webmvc`                   REST APIs using Spring MVC

  `spring-boot-starter-validation`               Request and object validation

  `spring-boot-starter-actuator`                 Health and monitoring endpoints

  `spring-cloud-starter-netflix-eureka-client`   Eureka registration and discovery

  `spring-boot-starter-data-jpa`                 Spring Data JPA and Hibernate

  `postgresql`                                   PostgreSQL JDBC driver

  `spring-boot-starter-flyway`                   Spring Boot Flyway integration

  `flyway-database-postgresql`                   Flyway support for PostgreSQL

  `spring-boot-starter-test`                     General test support

  `spring-boot-starter-data-jpa-test`            JPA-specific test support

  `spring-boot-starter-actuator-test`            Actuator test support

  `spring-boot-starter-validation-test`          Validation test support

  `spring-boot-starter-webmvc-test`              Spring MVC test support
  ----------------------------------------------------------------------------------

The Spring Cloud BOM is imported through Maven's `dependencyManagement`
section. It manages compatible Spring Cloud dependency versions without
adding every managed dependency to the application.

------------------------------------------------------------------------

## 14. Important concepts to remember

### `dependencies` vs `dependencyManagement`

-   `<dependencies>` declares libraries the project actually uses.
-   `<dependencyManagement>` centralizes dependency versions and
    configuration for dependencies.

A dependency listed only in `dependencyManagement` is not automatically
added to the application's classpath.

### Java constructor access modifiers

  -----------------------------------------------------------------------
  Modifier                            General accessibility
  ----------------------------------- -----------------------------------
  `public`                            Accessible from anywhere, subject
                                      to class visibility

  `protected`                         Accessible within the package and
                                      by subclasses, subject to Java
                                      access rules

  package-private                     Accessible within the same package

  `private`                           Accessible only within the
                                      declaring class, with certain
                                      language-level exceptions
  -----------------------------------------------------------------------

### Java validation vs database constraints

These protect data at different levels:

-   Constructor checks protect object creation through that constructor.
-   DTO validation will protect incoming API requests.
-   Database constraints protect stored data even when writes come from
    another code path.

Do not rely on only one layer for data integrity.

------------------------------------------------------------------------

## 15. Progress checklist

### Completed

-   [x] Created NEXORA monorepo structure.
-   [x] Documented the microservices architecture and ADR.
-   [x] Created the Eureka Discovery Server.
-   [x] Created the API Gateway.
-   [x] Created the Identity Service.
-   [x] Configured PostgreSQL database and dedicated role.
-   [x] Added Flyway dependencies and first migration.
-   [x] Applied `V1__create_users_table.sql` successfully.
-   [x] Created `AccountStatus` enum.
-   [x] Created the `User` JPA entity.
-   [x] Understood the protected no-argument constructor.
-   [x] Added a public constructor for creating new users.
-   [x] Created `UserRepository`.
-   [x] Added `findByEmail()`.
-   [x] Created `UserRepositoryTest`.
-   [x] Tested the not-found scenario.
-   [x] Tested saving and retrieving a user.
-   [x] Both repository tests passed.

### Next planned work

1.  Add a duplicate-email repository test.
2.  Review database constraint behavior and exception handling.
3.  Create the `UserService` business layer.
4.  Add registration request and response DTOs.
5.  Add request validation.
6.  Implement the registration workflow.
7.  Expose the registration endpoint through the controller.

These are planned next steps, not completed features.

------------------------------------------------------------------------

## 16. Learning approach

Continue building NEXORA one feature at a time.

For each step:

1.  Understand the purpose of the component.
2.  Understand why it belongs in that package or layer.
3.  Implement a small piece of code.
4.  Run a test.
5.  Review errors and understand the cause.
6.  Connect the implementation to practical backend engineering and
    interview concepts.

The goal is not just to make the application work. The goal is to
understand why the design works and be able to explain it confidently.
