package com.yms.orchestrator.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * In-memory users for the pet project: admin (ROLE_ADMIN), operator
 * (ROLE_OPERATOR), viewer (ROLE_VIEWER). Passwords are BCrypt-encoded.
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private final Map<String, UserDetails> users;

    public UserDetailsServiceImpl(PasswordEncoder passwordEncoder) {
        this.users = Map.of(
                "admin", User.withUsername("admin")
                        .password(passwordEncoder.encode("admin"))
                        .roles("ADMIN").build(),
                "operator", User.withUsername("operator")
                        .password(passwordEncoder.encode("operator"))
                        .roles("OPERATOR").build(),
                "viewer", User.withUsername("viewer")
                        .password(passwordEncoder.encode("viewer"))
                        .roles("VIEWER").build()
        );
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserDetails user = users.get(username);
        if (user == null) {
            throw new UsernameNotFoundException("User not found: " + username);
        }
        return user;
    }
}
