package com.nexora.identity.user.controller;

import com.nexora.identity.common.response.ApiResponse;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<String>> getCurrentUser(
            Authentication authentication
    ) {

        String userId = authentication.getPrincipal().toString();

        ApiResponse<String> response = new ApiResponse<>(
                true,
                "Current user retrieved successfully",
                userId,
                Instant.now(),
                List.of()
        );

        return ResponseEntity.ok(response);
    }
}
