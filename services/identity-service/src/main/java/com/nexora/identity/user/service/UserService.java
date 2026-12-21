
package com.nexora.identity.user.service;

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

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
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

        // 3. Save the user in PostgreSQL
        return userRepository.save(user);
    }
}
