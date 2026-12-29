package com.visitorlogbook.service;

import com.visitorlogbook.factory.UserFactoryRegistry;
import com.visitorlogbook.model.User;
import com.visitorlogbook.model.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class BootstrapAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final String email;
    private final String password;
    private final UserManagementService userService;
    private final UserFactoryRegistry factoryRegistry;

    public BootstrapAdminInitializer(
            @Value("${app.bootstrap-admin.email:}") String email,
            @Value("${app.bootstrap-admin.password:}") String password,
            UserManagementService userService,
            UserFactoryRegistry factoryRegistry) {
        this.email = email == null ? "" : email.trim();
        this.password = password == null ? "" : password;
        this.userService = userService;
        this.factoryRegistry = factoryRegistry;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() && password.isBlank()) {
            log.warn("No bootstrap administrator configured. Set BOOTSTRAP_ADMIN_EMAIL and BOOTSTRAP_ADMIN_PASSWORD for initial setup.");
            return;
        }
        if (email.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Both bootstrap administrator environment variables must be set together.");
        }
        User existing = userService.findByEmail(email);
        if (existing != null && !UserRole.ADMIN.name().equals(existing.getRole())) {
            throw new IllegalStateException("The configured bootstrap email already belongs to a non-administrator account.");
        }
        if (existing != null && !existing.isActive()) {
            existing.setPassword(password);
            existing.setActive(true);
            userService.update(existing);
            log.info("Re-enabled the configured administrator account for {}", email);
            return;
        }
        if (existing != null) {
            return;
        }
        User admin = factoryRegistry.create("System Administrator", email, password, UserRole.ADMIN);
        userService.save(admin);
        log.info("Created initial administrator account for {}", email);
    }
}
