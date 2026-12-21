
package com.nexora.identity.user.repository;

import com.nexora.identity.user.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import static org.assertj.core.api.Assertions.assertThat;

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

        // Arrange: Create a new user
        User user = new User(
                "nexora.test@gmail.com",
                "Sandip",
                "Mondal",
                "$2a$12$exampleHashedPasswordForTesting"
        );

        // Act: Save the user in PostgreSQL
        userRepository.saveAndFlush(user);

        // Retrieve the saved user using email
        var result = userRepository.findByEmail(
                "nexora.test@gmail.com"
        );

        // Assert: Verify the retrieved user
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
