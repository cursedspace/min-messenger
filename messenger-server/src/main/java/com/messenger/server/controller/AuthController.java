package com.messenger.server.controller;

import com.messenger.server.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record RegisterRequest(String login, String password, String name, String phone) {}

    public record LoginRequest(String login, String password) {}

    public record AuthResponse(Long id, String login, String name) {}

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@RequestBody RegisterRequest req) {
        AuthService.AuthUser user = authService.register(
                req == null ? null : req.login(),
                req == null ? null : req.password(),
                req == null ? null : req.name(),
                req == null ? null : req.phone()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AuthResponse(user.id(), user.login(), user.name()));
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody LoginRequest req) {
        AuthService.AuthUser user = authService.login(
                req == null ? null : req.login(),
                req == null ? null : req.password()
        );
        return new AuthResponse(user.id(), user.login(), user.name());
    }
}
