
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
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void shouldRegisterUserSuccessfully() {

        String email = "sandip@gmail.com";
        String firstName = "Sandip";
        String lastName = "Mondal";
        String rawPassword = "MyPassword@123";
        String encodedPassword = "encoded-password-value";

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode(rawPassword))
                .thenReturn(encodedPassword);

        User savedUser = new User(
                email,
                firstName,
                lastName,
                encodedPassword
        );

        when(userRepository.save(any(User.class)))
                .thenReturn(savedUser);

        User result = userService.registerUser(
                email,
                firstName,
                lastName,
                rawPassword
        );

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(userCaptor.capture());

        User capturedUser = userCaptor.getValue();

        assertThat(result.getEmail()).isEqualTo(email);
        assertThat(capturedUser.getFirstName()).isEqualTo(firstName);
        assertThat(capturedUser.getLastName()).isEqualTo(lastName);

        assertThat(capturedUser.getPasswordHash())
                .isEqualTo(encodedPassword);

        assertThat(capturedUser.getPasswordHash())
                .isNotEqualTo(rawPassword);

        verify(passwordEncoder).encode(rawPassword);
        verify(userRepository).findByEmail(email);
    }

    @Test
    void shouldThrowExceptionWhenEmailAlreadyExists() {

        String email = "sandip@gmail.com";
        String rawPassword = "MyPassword@123";

        User existingUser = new User(
                email,
                "Existing",
                "User",
                "existing-password-hash"
        );

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(existingUser));

        assertThatThrownBy(() ->
                userService.registerUser(
                        email,
                        "Sandip",
                        "Mondal",
                        rawPassword
                )
        )
                .isInstanceOf(EmailAlreadyRegisteredException.class)
                .hasMessage("Email is already registered");

        verify(passwordEncoder, never()).encode(anyString());
        verify(userRepository, never()).save(any(User.class));
    }
}
