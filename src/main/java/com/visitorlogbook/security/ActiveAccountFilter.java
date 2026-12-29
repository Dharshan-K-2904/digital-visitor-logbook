package com.visitorlogbook.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.visitorlogbook.dao.UserDAO;
import com.visitorlogbook.model.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

public class ActiveAccountFilter extends OncePerRequestFilter {

    private final UserDAO userDAO;
    private final ObjectMapper objectMapper;

    public ActiveAccountFilter(UserDAO userDAO, ObjectMapper objectMapper) {
        this.userDAO = userDAO;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            User user = userDAO.findByEmail(authentication.getName());
            String expectedAuthority = user == null ? "" : "ROLE_" + user.getRole();
            boolean roleChanged = authentication.getAuthorities().stream()
                    .noneMatch(authority -> authority.getAuthority().equals(expectedAuthority));
            if (user == null || !user.isActive() || roleChanged) {
                new SecurityContextLogoutHandler().logout(request, response, authentication);
                if (request.getRequestURI().startsWith("/api/")) {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                    objectMapper.writeValue(response.getOutputStream(), Map.of(
                            "type", "about:blank",
                            "title", "Unauthorized",
                            "status", HttpServletResponse.SC_UNAUTHORIZED,
                            "detail", "Account is inactive or its permissions have changed."));
                } else {
                    response.sendRedirect("/login?expired");
                }
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
