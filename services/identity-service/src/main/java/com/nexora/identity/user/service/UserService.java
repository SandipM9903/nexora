package com.nexora.identity.user.service;

import com.nexora.identity.auth.dto.RegisterResponse;
import com.nexora.identity.auth.mapper.RegisterMapper;
import com.nexora.identity.user.domain.User;
import com.nexora.identity.user.exception.EmailAlreadyRegisteredException;
import com.nexora.identity.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RegisterMapper registerMapper;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            RegisterMapper registerMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.registerMapper = registerMapper;
    }

    @Transactional
    public RegisterResponse registerUser(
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

        // 3. Create the User entity
        User user = new User(
                email,
                firstName,
                lastName,
                passwordHash
        );

        User savedUser = userRepository.saveAndFlush(user);
        // 3. Save the user in PostgreSQL
        return registerMapper.toRegisterResponse(savedUser);
    }
}
