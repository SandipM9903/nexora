package com.nexora.identity.user.service;

import com.nexora.identity.user.domain.User;
import com.nexora.identity.user.exception.EmailAlreadyRegisteredException;
import com.nexora.identity.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository){
        this.userRepository = userRepository;
    }

    @Transactional
    public User registerUser(String email, String firstName, String lastName){
        // 1. Check whether email already exists
        if(userRepository.findByEmail(email).isPresent()){
            throw new EmailAlreadyRegisteredException(
                    "Email is already registered"
            );
        }

        //2. Create the user object
        User user = new User(email, firstName, lastName);

        // 3. Save the user in PostgreSQL
        return userRepository.save(user);
    }

}
