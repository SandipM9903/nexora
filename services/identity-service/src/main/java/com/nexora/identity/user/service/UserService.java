package com.nexora.identity.user.service;

import com.nexora.identity.auth.dto.RegisterResponse;
import com.nexora.identity.auth.dto.RegistrationResult;
import com.nexora.identity.auth.mapper.RegisterMapper;
import com.nexora.identity.user.domain.User;
import com.nexora.identity.user.exception.EmailAlreadyRegisteredException;
import com.nexora.identity.user.repository.UserRepository;
import com.nexora.identity.verification.service.EmailVerificationService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RegisterMapper registerMapper;
    private final EmailVerificationService emailVerificationService;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            RegisterMapper registerMapper,
            EmailVerificationService emailVerificationService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.registerMapper = registerMapper;
        this.emailVerificationService = emailVerificationService;
    }

    @Transactional
    public RegistrationResult registerUser(
            String email,
            String firstName,
            String lastName,
            String rawPassword
    ) {

        // 1. Check whether the email already exists
        if (userRepository.findByEmail(email).isPresent()) {
            throw new EmailAlreadyRegisteredException(
                    "Email is already registered"
            );
        }

        // 2. Generate password hash using BCrypt
        String passwordHash = passwordEncoder.encode(rawPassword);

        // 3. Create User entity
        User user = new User(
                email,
                firstName,
                lastName,
                passwordHash
        );

        // 4. Save user in PostgreSQL
        User savedUser = userRepository.saveAndFlush(user);

        // 5. Create verification session and send OTP
        EmailVerificationService.IssuedVerification verification =
                emailVerificationService.createVerificationSession(savedUser);

        // 6. Map user entity to response DTO
        RegisterResponse registerResponse =
                registerMapper.toRegisterResponse(savedUser);

        // 7. Return user details and session token
        return new RegistrationResult(
                registerResponse,
                verification.sessionToken()
        );
    }
}
