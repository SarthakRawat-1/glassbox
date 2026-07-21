package dev.glassbox.service;

import dev.glassbox.api.dto.AuthResponse;
import dev.glassbox.api.dto.LoginRequest;
import dev.glassbox.api.dto.RegisterRequest;
import dev.glassbox.domain.AppRole;
import dev.glassbox.domain.AppUser;
import dev.glassbox.domain.AuthenticatedUser;
import dev.glassbox.repository.AppUserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AuthResponse register(RegisterRequest request) {
        AppUser user = appUserRepository.create(
                normalizeEmail(request.email()),
                request.displayName().trim(),
                passwordEncoder.encode(request.password()),
                AppRole.ENGINEER
        );
        return response(user);
    }

    public AuthResponse login(LoginRequest request) {
        AppUser user = appUserRepository.findByEmail(request.email())
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.passwordHash())) {
            throw new IllegalArgumentException("Invalid email or password");
        }
        appUserRepository.markLogin(user.id());
        return response(user);
    }

    public void logout(AuthenticatedUser user) {
        jwtService.deny(user);
    }

    private AuthResponse response(AppUser user) {
        return new AuthResponse(jwtService.issue(user), user.id(), user.email(), user.displayName(), user.role().name());
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
