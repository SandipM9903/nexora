# NEXORA Learning Notes 2
## UserService, SOLID Foundations, Spring Dependency Injection, and Mockito Testing

These notes cover the learning completed after the initial Identity Service notes.

## 1. UserService implementation

```java
@Service
public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public User registerUser(String email, String firstName, String lastName) {
        if (userRepository.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException("Email is already registered");
        }

        User user = new User(email, firstName, lastName);
        return userRepository.save(user);
    }
}
```

`@Service` marks the class as a Spring-managed service component. Spring detects it during component scanning and manages its bean.

The service coordinates the registration use case:
1. Check whether the email already exists.
2. Reject registration if it does.
3. Construct a `User` domain object.
4. Ask the repository to save it.
5. Return the saved user.

The service owns the use-case workflow. The repository owns persistence operations.

The email lookup is useful, but it cannot guarantee uniqueness under concurrent requests. Two requests might both check before either saves. The database unique constraint remains the final protection. Handling that race is a future improvement.

## 2. Spring IoC and Dependency Injection

**Inversion of Control (IoC)** means the framework manages object creation and wiring rather than application classes manually constructing all their dependencies.

**Dependency Injection (DI)** is the technique Spring uses to provide an object with the dependencies it needs.

```java
private final UserRepository userRepository;

public UserService(UserRepository userRepository) {
    this.userRepository = userRepository;
}
```

Spring supplies the `UserRepository` bean through the constructor.

Constructor injection is useful because:
- Required dependencies are explicit.
- The object cannot be constructed without its required dependency.
- It supports `final` fields.
- Unit tests can pass a mock dependency.
- It avoids field injection.

With one constructor, Spring does not require `@Autowired` on that constructor.

## 3. Understanding `private final`

```java
private final UserRepository userRepository;
```

- `private` restricts direct access to the field from outside the class.
- `final` means the field reference can be assigned only once, normally in the constructor.

This is not allowed after construction:

```java
userRepository = anotherRepository;
```

Calling a method on the referenced object is allowed:

```java
userRepository.save(user);
```

### Reference reassignment versus object mutation

```java
User user = new User("a@example.com", "A", "User");
user = new User("b@example.com", "B", "User");
```

The variable is reassigned to refer to a different object.

With a final reference:

```java
final User user = new User("a@example.com", "A", "User");
```

Reassigning `user` is not allowed. However, `final` does not automatically make the referenced object immutable. If the object exposes methods that change its fields, its state may still be mutated.

Remember:
- A final reference cannot point to a different object after assignment.
- Object mutability determines whether the object's internal state can change.

## 4. Spring Singleton scope versus GoF Singleton

Spring beans are singleton-scoped by default. Spring creates one bean instance per application context and shares it wherever that bean is injected in that context. Multiple application contexts can each have their own instance.

The GoF Singleton is a general object-creation design pattern in which the class's design controls access to a single instance.

Because a singleton-scoped service is shared, do not store request-specific mutable data in its instance fields. Multiple requests may use the same service instance concurrently.

## 5. SOLID principles introduced

SOLID stands for:
- S: Single Responsibility Principle
- O: Open/Closed Principle
- L: Liskov Substitution Principle
- I: Interface Segregation Principle
- D: Dependency Inversion Principle

Only SRP and an initial introduction to DIP have been covered so far.

### Single Responsibility Principle (SRP)

A class should have one cohesive responsibility, or one main reason to change. It does not mean a class can have only one method.

In NEXORA:
- `UserService` coordinates user-related application logic.
- `UserRepository` handles persistence.
- `User` represents the user domain entity and its state.
- A future email service can own email delivery.
- A future OTP component can own OTP generation and verification.

`UserService` should not become responsible for registration, email delivery, OTP generation, JWT creation, and document uploads all at once.

### Dependency Inversion Principle (DIP): initial understanding

DIP encourages high-level policy code not to depend directly on low-level implementation details. Both should depend on abstractions.

`UserService` depends on the `UserRepository` abstraction, not on a concrete repository implementation it creates itself. Spring Data provides the implementation and Spring injects it.

This is an initial practical introduction. Abstraction boundaries and when to introduce interfaces will be studied more deeply later.

## 6. Repository integration tests

File: `src/test/java/com/nexora/identity/user/repository/UserRepositoryTest.java`

```java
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
                "Mondal"
        );

        userRepository.saveAndFlush(user);

        var result = userRepository.findByEmail("nexora.test@gmail.com");

        assertThat(result).isPresent();
        assertThat(result.get().getEmail()).isEqualTo("nexora.test@gmail.com");
        assertThat(result.get().getFirstName()).isEqualTo("Sandip");
        assertThat(result.get().getLastName()).isEqualTo("Mondal");
    }
}
```

Key concepts:
- `@DataJpaTest` loads a focused JPA test slice.
- `Replace.NONE` prevents Spring Boot from replacing the configured datasource with an embedded database. These tests use the configured PostgreSQL database.
- `@Autowired` injects the repository bean.
- `saveAndFlush()` sends pending SQL to the database, which can surface constraint errors immediately.
- These tests are transactional by default and normally roll back after each test.

The tests verify that an unknown email returns an empty `Optional`, and that a saved user can be found by email with the expected fields.

## 7. UserService unit tests with Mockito

File: `src/test/java/com/nexora/identity/user/service/UserServiceTest.java`

```java
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void shouldRegisterUserSuccessfully() {
        // Arrange
        String email = "newuser@gmail.com";
        User user = new User(email, "Sandip", "Mondal");

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        when(userRepository.save(any(User.class)))
                .thenReturn(user);

        // Act
        User result = userService.registerUser(
                email, "Sandip", "Mondal"
        );

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getEmail()).isEqualTo(email);
        assertThat(result.getFirstName()).isEqualTo("Sandip");
        assertThat(result.getLastName()).isEqualTo("Mondal");

        verify(userRepository).findByEmail(email);

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(userCaptor.capture());

        User capturedUser = userCaptor.getValue();

        assertThat(capturedUser.getEmail()).isEqualTo(email);
        assertThat(capturedUser.getFirstName()).isEqualTo("Sandip");
        assertThat(capturedUser.getLastName()).isEqualTo("Mondal");
    }

    @Test
    void shouldThrowExceptionWhenEmailAlreadyExists() {
        // Arrange
        String email = "existing@gmail.com";
        User existingUser = new User(email, "Existing", "User");

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(existingUser));

        // Act & Assert
        assertThatThrownBy(() ->
                userService.registerUser(email, "Sandip", "Mondal")
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Email is already registered");

        verify(userRepository, never()).save(any(User.class));
    }
}
```

### Mockito annotations and methods

- `@ExtendWith(MockitoExtension.class)`: integrates Mockito with JUnit 5 and initializes Mockito annotations.
- `@Mock`: creates a mock repository. It does not connect to PostgreSQL.
- `@InjectMocks`: creates the service under test and injects its mock dependency, using the constructor here.
- `when(...).thenReturn(...)`: configures what the mock returns for a call.
- `verify(...)`: checks that a method was called.
- `never()`: checks that a method was not called.
- `any(User.class)`: matches an argument compatible with `User`.
- `assertThatThrownBy(...)`: checks that an operation throws an exception.
- `isInstanceOf(...)`: checks the exception type.
- `hasMessage(...)`: checks the exact exception message.

### Why `never()` matters

```java
verify(userRepository, never()).save(any(User.class));
```

If the email already exists, registration must be rejected without trying to save another user.

### Arrange, Act, Assert (AAA)

1. Arrange: prepare test data and configure mocks.
2. Act: call the method under test.
3. Assert: check the result and relevant interactions.

This structure makes tests easier to read and debug.

## 8. ArgumentCaptor

Sometimes verifying that a method was called is not enough. A test may also need to inspect the actual object passed to that method.

```java
ArgumentCaptor<User> userCaptor =
        ArgumentCaptor.forClass(User.class);

verify(userRepository).save(userCaptor.capture());

User capturedUser = userCaptor.getValue();
```

The test can inspect the captured object's fields:

```java
assertThat(capturedUser.getEmail()).isEqualTo(email);
assertThat(capturedUser.getFirstName()).isEqualTo("Sandip");
assertThat(capturedUser.getLastName()).isEqualTo("Mondal");
```

In this test, the mock is configured to return a particular `user` object from `save()`. The captor independently captures the actual argument that `UserService` passed into `save()`. This lets the test inspect what the service constructed and handed to the repository, rather than only checking the mocked return value.

## 9. Unit tests versus integration tests

| Aspect | Unit test | Repository integration test |
|---|---|---|
| Example | `UserServiceTest` | `UserRepositoryTest` |
| Main target | Service business logic | JPA repository and persistence mapping |
| Repository | Mockito mock | Real Spring Data repository |
| Database | Not required | Configured PostgreSQL in this setup |
| Typical setup | `MockitoExtension` | `@DataJpaTest` |
| Verifies | Decisions and interactions | Persistence behaviour and mapping |

Both test types are useful because they answer different questions.

## 10. Debugging lesson: exception message mismatch

A test can fail when the expected message differs from the actual message thrown by the service.

For example, if the service throws:

```java
throw new IllegalArgumentException("Email Id already exist");
```

but the test expects:

```java
.hasMessage("Email is already registered");
```

the message assertion fails even though the exception type is correct. The service message and expected test message were made consistent.

## 11. Progress checklist

- [x] Implemented the `UserService` registration workflow.
- [x] Used constructor injection.
- [x] Learned the foundations of Spring IoC and Dependency Injection.
- [x] Understood `private` and `final`.
- [x] Distinguished reference reassignment from object mutation.
- [x] Distinguished Spring singleton scope from the GoF Singleton pattern.
- [x] Introduced SRP and DIP.
- [x] Created repository integration tests.
- [x] Created service unit tests with Mockito.
- [x] Used `@Mock` and `@InjectMocks`.
- [x] Used `when().thenReturn()`.
- [x] Used `verify()` and `never()`.
- [x] Tested exception type and message.
- [x] Used `ArgumentCaptor` to inspect the `User` passed to `save()`.
- [x] Ran the repository and service tests successfully.

## 12. Upcoming learning steps

1. Replace the generic `IllegalArgumentException` with a meaningful custom business exception.
2. Write tests for the custom exception.
3. Study request validation and database uniqueness handling, including concurrent registration attempts.
4. Continue SOLID with OCP, LSP, and ISP.
5. Build the registration API with request DTOs, validation, controller, and global exception handling.
6. Continue with email verification, OTP/session verification, JWT, and authorization.

**Learning approach:** Continue NEXORA one step at a time. Understand what each concept is, why it is needed, where it belongs in NEXORA, then implement and test it before moving forward.
