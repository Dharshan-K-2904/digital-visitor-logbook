package com.visitorlogbook.security;

import com.visitorlogbook.dao.UserDAO;
import com.visitorlogbook.model.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserDAO userDAO;

    public DatabaseUserDetailsService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        User user = userDAO.findByEmail(email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
        if (user == null) {
            throw new UsernameNotFoundException("Invalid email or password.");
        }
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPassword())
                .roles(user.getRole())
                .disabled(!user.isActive())
                .build();
    }
}
