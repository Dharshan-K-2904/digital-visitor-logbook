package com.visitorlogbook.controller;

import com.visitorlogbook.factory.UserFactoryRegistry;
import com.visitorlogbook.model.User;
import com.visitorlogbook.model.UserRole;
import com.visitorlogbook.service.UserManagementService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * AuthController – Handles user authentication and self-registration.
 *
 * Design principles applied:
 *  - SRP : only responsible for auth / session concerns.
 *  - DIP : depends on {@link UserManagementService} interface, not any DAO impl.
 *  - Factory Method : uses {@link UserFactoryRegistry} to select the correct
 *                     concrete {@link com.visitorlogbook.factory.UserFactory}
 *                     at runtime (GoF Factory Method Pattern).
 */
@Controller
public class AuthController {

    private final UserManagementService userService;
    private final UserFactoryRegistry   factoryRegistry;

    /**
     * Constructor injection – both collaborators are injected as abstractions (DIP).
     */
    public AuthController(UserManagementService userService,
                          UserFactoryRegistry factoryRegistry) {
        this.userService     = userService;
        this.factoryRegistry = factoryRegistry;
    }

    // ── Root ──────────────────────────────────────────────────────────────────

    @GetMapping("/")
    public String root() {
        return "redirect:/login";
    }

    // ── Login ─────────────────────────────────────────────────────────────────

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String error,
                            @RequestParam(required = false) String logout,
                            @RequestParam(required = false) String expired,
                            HttpSession session,
                            Model model) {
        if (session.getAttribute("user") != null) {
            return dashboardFor((User) session.getAttribute("user"));
        }
        if (error != null) {
            model.addAttribute("error", "Invalid credentials or account disabled.");
        }
        if (logout != null) {
            model.addAttribute("success", "You have been signed out.");
        }
        if (expired != null) {
            model.addAttribute("error", "Your account is inactive or its permissions changed. Please sign in again.");
        }
        return "auth/login";
    }

    // ── Registration ──────────────────────────────────────────────────────────

    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("user", new User());
        return "auth/register";
    }

    @PostMapping("/register")
    public String registerUser(@RequestParam String name,
                               @RequestParam String email,
                               @RequestParam String password,
                               RedirectAttributes ra) {
        // GoF Factory Method Pattern:
        // Public registration can create visitors only; other roles are provisioned by administrators.
        User newUser;
        try {
            newUser = factoryRegistry.create(
                    name,
                    email,
                    password,
                    UserRole.VISITOR
            );
        } catch (IllegalArgumentException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
            return "redirect:/register";
        }

        // Service handles duplicate-email check (SRP, DIP).
        User saved;
        try {
            saved = userService.register(newUser);
        } catch (IllegalArgumentException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
            return "redirect:/register";
        }
        if (saved == null) {
            ra.addFlashAttribute("error", "Email already registered.");
            return "redirect:/register";
        }

        ra.addFlashAttribute("success", "Registration successful! Please log in.");
        return "redirect:/login";
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Role-based redirect after successful login.
     * Uses {@link UserRole} enum so no raw String literals appear here (OCP).
     */
    private String dashboardFor(User user) {
        UserRole role = UserRole.fromString(user.getRole());
        return "redirect:" + role.getDefaultPath();
    }
}