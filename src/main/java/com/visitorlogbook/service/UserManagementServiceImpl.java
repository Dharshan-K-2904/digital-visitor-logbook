package com.visitorlogbook.service;

import com.visitorlogbook.dao.UserDAO;
import com.visitorlogbook.model.User;
import com.visitorlogbook.model.UserRole;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * UserManagementServiceImpl – concrete implementation of {@link UserManagementService}.
 *
 * Encapsulates all user business logic and delegates persistence to
 * the {@link UserDAO} abstraction (DAO Pattern / DIP).
 *
 * Design Patterns applied:
 *  - DAO Pattern   : all DB access via {@link UserDAO} interface.
 *
 * Design Principles:
 *  - Single Responsibility : owns user business logic; nothing else.
 *  - Dependency Inversion  : depends on {@link UserDAO} interface.
 *  - Separation of Concerns: auth logic here; DB details in DAO impl.
 */
@Service
public class UserManagementServiceImpl implements UserManagementService {

    private final UserDAO userDAO;
    private final PasswordEncoder passwordEncoder;

    public UserManagementServiceImpl(UserDAO userDAO, PasswordEncoder passwordEncoder) {
        this.userDAO = userDAO;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public User authenticate(String email, String password) {
        if (email == null || password == null) return null;
        User user = userDAO.findByEmail(normalizeEmail(email));
        if (user == null || !user.isActive() || !passwordEncoder.matches(password, user.getPassword())) {
            return null;
        }
        return withoutPassword(user);
    }

    @Override
    @Transactional
    public User register(User user) {
        validateUser(user, true);
        if (UserRole.fromString(user.getRole()) != UserRole.VISITOR) {
            throw new IllegalArgumentException("Public registration is limited to visitor accounts.");
        }
        user.setEmail(normalizeEmail(user.getEmail()));
        if (userDAO.findByEmail(user.getEmail()) != null) return null;
        user.setActive(true);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        try {
            userDAO.save(user);
        } catch (DuplicateKeyException exception) {
            return null;
        }
        return withoutPassword(user);
    }

    @Override public List<User> findAll() { return userDAO.findAll().stream().map(UserManagementServiceImpl::withoutPassword).toList(); }
    @Override public User findById(Long id) { return withoutPassword(userDAO.findById(id)); }
    @Override public User findByEmail(String email) { return withoutPassword(userDAO.findByEmail(normalizeEmail(email))); }
    @Override public List<User> findByRole(String role) {
        return userDAO.findByRole(UserRole.fromString(role).name()).stream()
                .map(UserManagementServiceImpl::withoutPassword).toList();
    }

    @Override
    @Transactional
    public void save(User user) {
        validateUser(user, true);
        user.setRole(UserRole.fromString(user.getRole()).name());
        user.setEmail(normalizeEmail(user.getEmail()));
        if (userDAO.findByEmail(user.getEmail()) != null) {
            throw new IllegalArgumentException("Email address is already registered.");
        }
        user.setActive(true);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        try {
            userDAO.save(user);
        } catch (DuplicateKeyException exception) {
            throw new IllegalArgumentException("Email address is already registered.", exception);
        } finally {
            user.setPassword(null);
        }
    }

    @Override
    @Transactional
    public void update(User user) {
        if (user == null || user.getId() == null || userDAO.findById(user.getId()) == null) {
            throw new IllegalArgumentException("User account was not found.");
        }
        validateUser(user, false);
        user.setRole(UserRole.fromString(user.getRole()).name());
        user.setEmail(normalizeEmail(user.getEmail()));
        User existing = userDAO.findByEmail(user.getEmail());
        if (existing != null && !existing.getId().equals(user.getId())) {
            throw new IllegalArgumentException("Email address is already registered.");
        }
        if (user.getPassword() != null && !user.getPassword().isBlank()) {
            validatePassword(user.getPassword());
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        } else {
            user.setPassword(null);
        }
        try {
            userDAO.update(user);
        } catch (DuplicateKeyException exception) {
            throw new IllegalArgumentException("Email address is already registered.", exception);
        } finally {
            user.setPassword(null);
        }
    }

    @Override
    @Transactional
    public void delete(Long id) {
        User user = userDAO.findById(id);
        if (user == null) {
            throw new IllegalArgumentException("User account was not found.");
        }
        user.setActive(false);
        user.setPassword(null);
        userDAO.update(user);
    }

    @Override
    @Transactional
    public void toggleStatus(Long id) {
        if (userDAO.findById(id) == null) throw new IllegalArgumentException("User account was not found.");
        userDAO.toggleStatus(id);
    }
    @Override public long countByRole(String role) { return userDAO.countByRole(UserRole.fromString(role).name()); }

    private static void validateUser(User user, boolean passwordRequired) {
        if (user == null) throw new IllegalArgumentException("User details are required.");
        if (user.getName() == null || user.getName().isBlank() || user.getName().trim().length() > 100) {
            throw new IllegalArgumentException("Name is required and must be at most 100 characters.");
        }
        String email = user.getEmail();
        if (email == null || email.length() > 254 || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("A valid email address is required.");
        }
        user.setName(user.getName().trim());
        user.setRole(UserRole.fromString(user.getRole()).name());
        if (passwordRequired || (user.getPassword() != null && !user.getPassword().isBlank())) {
            validatePassword(user.getPassword());
        }
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must be at least 12 characters and no more than 72 UTF-8 bytes.");
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private static User withoutPassword(User user) {
        if (user == null) return null;
        User safe = new User(user.getName(), user.getEmail(), null, user.getRole());
        safe.setId(user.getId());
        safe.setActive(user.isActive());
        safe.setCreatedAt(user.getCreatedAt());
        return safe;
    }
}
