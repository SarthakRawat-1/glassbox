package dev.glassbox.config;

import dev.glassbox.domain.AppRole;
import dev.glassbox.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DemoAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoAdminBootstrap.class);

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;
    private final String email;
    private final String displayName;
    private final String password;

    public DemoAdminBootstrap(
            AppUserRepository appUserRepository,
            PasswordEncoder passwordEncoder,
            @Value("${glassbox.demo-admin.enabled:false}") boolean enabled,
            @Value("${glassbox.demo-admin.email:admin@example.com}") String email,
            @Value("${glassbox.demo-admin.display-name:Demo Admin}") String displayName,
            @Value("${glassbox.demo-admin.password:}") String password
    ) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
        this.email = email;
        this.displayName = displayName;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
        String normalizedName = displayName == null || displayName.isBlank() ? "Demo Admin" : displayName.trim();
        if (normalizedEmail.isBlank() || password == null || password.length() < 8) {
            throw new IllegalStateException("DEMO_ADMIN_ENABLED=true requires DEMO_ADMIN_EMAIL and DEMO_ADMIN_PASSWORD with at least 8 characters");
        }
        String passwordHash = passwordEncoder.encode(password);
        appUserRepository.findByEmail(normalizedEmail)
                .map(existing -> appUserRepository.updateCredentialsAndRole(normalizedEmail, normalizedName, passwordHash, AppRole.ADMIN))
                .orElseGet(() -> appUserRepository.create(normalizedEmail, normalizedName, passwordHash, AppRole.ADMIN));
        log.info("demo_admin_ready email={}", normalizedEmail);
    }
}
