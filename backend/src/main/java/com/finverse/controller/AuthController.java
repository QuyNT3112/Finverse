package com.finverse.controller;

import com.finverse.dto.auth.AuthResponse;
import com.finverse.dto.auth.LoginRequest;
import com.finverse.dto.auth.RegisterRequest;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.FinverseAuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/finverse/auth")
public class AuthController {

    private final FinverseAuthService authService;

    public AuthController(FinverseAuthService authService) {
        this.authService = authService;
    }

    /** POST /api/finverse/auth/register – create account & seed default categories */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    /** POST /api/finverse/auth/login – authenticate and return JWT */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    /** GET /api/finverse/auth/me – return current user info */
    @GetMapping("/me")
    public ResponseEntity<AuthResponse> me(@AuthenticationPrincipal FinverseUserPrincipal principal) {
        return ResponseEntity.ok(authService.getCurrentUser(principal));
    }
}
