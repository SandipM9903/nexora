package com.nexora.identity.auth.mapper;

import com.nexora.identity.auth.dto.RegisterResponse;
import com.nexora.identity.user.domain.User;
import org.springframework.stereotype.Component;

@Component
public class RegisterMapper {

    public RegisterResponse toRegisterResponse(User user) {

        return new RegisterResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getAccountStatus(),
                user.getCreatedAt()
        );
    }
}
