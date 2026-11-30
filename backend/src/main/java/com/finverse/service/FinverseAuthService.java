package com.finverse.service;

import com.finverse.config.DefaultCategorySeeder;
import com.finverse.config.DefaultWalletSeeder;
import com.finverse.dto.auth.AuthResponse;
import com.finverse.dto.auth.LoginRequest;
import com.finverse.dto.auth.RegisterRequest;
import com.finverse.entity.User;
import com.finverse.exception.DuplicateResourceException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.UserRepository;
import com.finverse.security.FinverseJwtService;
import com.finverse.security.FinverseUserPrincipal;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class FinverseAuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authManager;
    private final FinverseJwtService jwtService;
    private final DefaultCategorySeeder categorySeeder;
    private final DefaultWalletSeeder walletSeeder;

    public FinverseAuthService(UserRepository userRepository,
                               PasswordEncoder passwordEncoder,
                               AuthenticationManager authManager,
                               FinverseJwtService jwtService,
                               DefaultCategorySeeder categorySeeder,
                               DefaultWalletSeeder walletSeeder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authManager = authManager;
        this.jwtService = jwtService;
        this.categorySeeder = categorySeeder;
        this.walletSeeder = walletSeeder;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email '" + email + "' đã được sử dụng");
        }

        User user = new User(email, passwordEncoder.encode(request.password()), request.fullName().trim());
        User saved = userRepository.save(user);

        // Seed default categories & wallets for the new user
        categorySeeder.seedDefaultCategories(saved);
        walletSeeder.seedDefaultWallets(saved);

        FinverseUserPrincipal principal = new FinverseUserPrincipal(saved);
        String token = jwtService.generateToken(principal);
        return toAuthResponse(token, saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Authentication auth = authManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password()));

        FinverseUserPrincipal principal = (FinverseUserPrincipal) auth.getPrincipal();
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Tài khoản không tồn tại"));

        String token = jwtService.generateToken(principal);
        return toAuthResponse(token, user);
    }

    @Transactional(readOnly = true)
    public AuthResponse getCurrentUser(FinverseUserPrincipal principal) {
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Tài khoản không tồn tại"));
        String token = jwtService.generateToken(new FinverseUserPrincipal(user));
        return toAuthResponse(token, user);
    }

    private AuthResponse toAuthResponse(String token, User user) {
        return new AuthResponse(token, "Bearer", user.getUserId(),
                user.getEmail(), user.getFullName(), user.getCreatedAt());
    }
}
