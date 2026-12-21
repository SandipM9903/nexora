
package com.nexora.identity.common.exception;

import com.nexora.identity.user.exception.EmailAlreadyRegisteredException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturn409WhenEmailAlreadyRegistered() throws Exception {

        mockMvc.perform(get("/test/duplicate-email"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message")
                        .value("Email is already registered"))
                .andExpect(jsonPath("$.path")
                        .value("/test/duplicate-email"));
    }

    @Test
    void shouldReturn500WhenUnexpectedExceptionOccurs() throws Exception {

        mockMvc.perform(get("/test/unexpected-error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error")
                        .value("Internal Server Error"))
                .andExpect(jsonPath("$.message")
                        .value("An unexpected error occurred"))
                .andExpect(jsonPath("$.path")
                        .value("/test/unexpected-error"));
    }

    @RestController
    static class TestController {

        @GetMapping("/test/duplicate-email")
        public String duplicateEmail() {
            throw new EmailAlreadyRegisteredException(
                    "Email is already registered"
            );
        }

        @GetMapping("/test/unexpected-error")
        public String unexpectedError() {
            throw new IllegalStateException("Something went wrong internally");
        }
    }
}
