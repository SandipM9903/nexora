package com.nexora.identity.user.service;

import com.nexora.identity.user.domain.User;
import com.nexora.identity.user.exception.EmailAlreadyRegisteredException;
import com.nexora.identity.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void shouldRegisterUserSuccessfully() {

        // Arrange
        String email = "newuser@gmail.com";

        User user = new User(
                email,
                "Sandip",
                "Mondal"
        );

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        when(userRepository.save(any(User.class)))
                .thenReturn(user);

        // Act
        User result = userService.registerUser(
                email,
                "Sandip",
                "Mondal"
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

        assertThat(capturedUser.getEmail())
                .isEqualTo(email);

        assertThat(capturedUser.getFirstName())
                .isEqualTo("Sandip");

        assertThat(capturedUser.getLastName())
                .isEqualTo("Mondal");
    }

    @Test
    void shouldThrowExceptionWhenEmailAlreadyExists() {

        // Arrange
        String email = "existing@gmail.com";

        User existingUser = new User(
                email,
                "Existing",
                "User"
        );

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(existingUser));

        // Act & Assert
        assertThatThrownBy(() ->
                userService.registerUser(
                        email,
                        "Sandip",
                        "Mondal"
                )
        )
                .isInstanceOf(EmailAlreadyRegisteredException.class)
                .hasMessage("Email is already registered");

        // Verify that save was never called
        verify(userRepository, never()).save(any(User.class));
    }

}
