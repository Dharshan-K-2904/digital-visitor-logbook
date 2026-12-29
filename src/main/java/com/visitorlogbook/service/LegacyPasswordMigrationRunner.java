package com.visitorlogbook.service;

import com.visitorlogbook.dao.UserDAO;
import com.visitorlogbook.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LegacyPasswordMigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LegacyPasswordMigrationRunner.class);

    private final UserDAO userDAO;
    private final PasswordEncoder passwordEncoder;

    public LegacyPasswordMigrationRunner(UserDAO userDAO, PasswordEncoder passwordEncoder) {
        this.userDAO = userDAO;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        int migrated = 0;
        int disabled = 0;
        for (User user : userDAO.findAll()) {
            String storedPassword = user.getPassword();
            boolean changed = false;
            if (storedPassword != null && !storedPassword.startsWith("$2")) {
                user.setPassword(passwordEncoder.encode(storedPassword));
                migrated++;
                changed = true;
            }
            if (isDemoAccount(user.getEmail()) && user.isActive()) {
                user.setActive(false);
                disabled++;
                changed = true;
            }
            if (changed) {
                userDAO.update(user);
            }
        }
        if (migrated > 0) {
            log.warn("Converted {} legacy plaintext password(s) to BCrypt during startup.", migrated);
        }
        if (disabled > 0) {
            log.warn("Disabled {} known demo account(s); set bootstrap administrator variables to provision a new admin.", disabled);
        }
    }

    private static boolean isDemoAccount(String email) {
        return "admin@test.com".equalsIgnoreCase(email)
                || "host@test.com".equalsIgnoreCase(email)
                || "security@test.com".equalsIgnoreCase(email)
                || "visitor@test.com".equalsIgnoreCase(email);
    }
}
