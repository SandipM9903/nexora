//
//package com.nexora.identity.user.service;
//
//import com.nexora.identity.auth.dto.RegisterResponse;
//import com.nexora.identity.auth.mapper.RegisterMapper;
//import com.nexora.identity.user.domain.AccountStatus;
//import com.nexora.identity.user.domain.User;
//import com.nexora.identity.user.exception.EmailAlreadyRegisteredException;
//import com.nexora.identity.user.repository.UserRepository;
//
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.api.extension.ExtendWith;
//
//import org.mockito.ArgumentCaptor;
//import org.mockito.InjectMocks;
//import org.mockito.Mock;
//import org.mockito.junit.jupiter.MockitoExtension;
//
//import org.springframework.security.crypto.password.PasswordEncoder;
//
//import java.time.Instant;
//import java.util.Optional;
//import java.util.UUID;
//
//import static org.assertj.core.api.Assertions.assertThat;
//import static org.assertj.core.api.Assertions.assertThatThrownBy;
//import static org.mockito.Mockito.*;
//
//@ExtendWith(MockitoExtension.class)
//class UserServiceTest {
//
//    @Mock
//    private UserRepository userRepository;
//
//    @Mock
//    private PasswordEncoder passwordEncoder;
//
//    @Mock
//    private RegisterMapper registerMapper;
//
//    @InjectMocks
//    private UserService userService;
//
//    @Test
//    void shouldRegisterUserSuccessfully() {
//
//        // Arrange
//        String email = "sandip@gmail.com";
//        String firstName = "Sandip";
//        String lastName = "Mondal";
//        String rawPassword = "MyPassword@123";
//        String encodedPassword = "encoded-password-value";
//
//        when(userRepository.findByEmail(email))
//                .thenReturn(Optional.empty());
//
//        when(passwordEncoder.encode(rawPassword))
//                .thenReturn(encodedPassword);
//
//        User savedUser = new User(
//                email,
//                firstName,
//                lastName,
//                encodedPassword
//        );
//
//        when(userRepository.save(any(User.class)))
//                .thenReturn(savedUser);
//
//        RegisterResponse expectedResponse = new RegisterResponse(
//                UUID.randomUUID(),
//                email,
//                firstName,
//                lastName,
//                AccountStatus.PENDING_VERIFICATION,
//                Instant.now()
//        );
//
//        when(registerMapper.toRegisterResponse(savedUser))
//                .thenReturn(expectedResponse);
//
//        // Act
//        RegisterResponse result = userService.registerUser(
//                email,
//                firstName,
//                lastName,
//                rawPassword
//        );
//
//        // Assert
//        assertThat(result).isNotNull();
//        assertThat(result.getEmail()).isEqualTo(email);
//        assertThat(result.getFirstName()).isEqualTo(firstName);
//        assertThat(result.getLastName()).isEqualTo(lastName);
//        assertThat(result.getAccountStatus())
//                .isEqualTo(AccountStatus.PENDING_VERIFICATION);
//
//        // Capture the User entity passed to repository.save()
//        ArgumentCaptor<User> userCaptor =
//                ArgumentCaptor.forClass(User.class);
//
//        verify(userRepository).save(userCaptor.capture());
//
//        User capturedUser = userCaptor.getValue();
//
//        assertThat(capturedUser.getEmail()).isEqualTo(email);
//        assertThat(capturedUser.getFirstName()).isEqualTo(firstName);
//        assertThat(capturedUser.getLastName()).isEqualTo(lastName);
//
//        // Verify password was hashed before saving
//        assertThat(capturedUser.getPasswordHash())
//                .isEqualTo(encodedPassword);
//
//        assertThat(capturedUser.getPasswordHash())
//                .isNotEqualTo(rawPassword);
//
//        // Verify interactions
//        verify(userRepository).findByEmail(email);
//        verify(passwordEncoder).encode(rawPassword);
//        verify(registerMapper).toRegisterResponse(savedUser);
//    }
//
//    @Test
//    void shouldThrowExceptionWhenEmailAlreadyExists() {
//
//        // Arrange
//        String email = "sandip@gmail.com";
//        String rawPassword = "MyPassword@123";
//
//        User existingUser = new User(
//                email,
//                "Existing",
//                "User",
//                "existing-password-hash"
//        );
//
//        when(userRepository.findByEmail(email))
//                .thenReturn(Optional.of(existingUser));
//
//        // Act & Assert
//        assertThatThrownBy(() ->
//                userService.registerUser(
//                        email,
//                        "Sandip",
//                        "Mondal",
//                        rawPassword
//                )
//        )
//                .isInstanceOf(EmailAlreadyRegisteredException.class)
//                .hasMessage("Email is already registered");
//
//        // Verify that further operations never happen
//        verify(passwordEncoder, never()).encode(anyString());
//
//        verify(userRepository, never()).save(any(User.class));
//
//        verify(registerMapper, never())
//                .toRegisterResponse(any(User.class));
//    }
//}
