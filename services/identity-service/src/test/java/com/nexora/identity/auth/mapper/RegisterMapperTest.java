package com.nexora.identity.auth.mapper;

import com.nexora.identity.auth.dto.RegisterResponse;
import com.nexora.identity.user.domain.AccountStatus;
import com.nexora.identity.user.domain.User;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RegisterMapperTest {

    private final RegisterMapper registerMapper = new RegisterMapper();

    @Test
    void shouldConvertUserEntityToRegisterResponse() {

        User user = new User(
                "sandip@example.com",
                "Sandip",
                "Mondal",
                "$2a$12$exampleHashedPassword"
        );

        RegisterResponse response =
                registerMapper.toRegisterResponse(user);

        assertThat(response).isNotNull();
        assertThat(response.getEmail()).isEqualTo("sandip@example.com");
        assertThat(response.getFirstName()).isEqualTo("Sandip");
        assertThat(response.getLastName()).isEqualTo("Mondal");
        assertThat(response.getAccountStatus())
                .isEqualTo(AccountStatus.PENDING_VERIFICATION);
    }
}
