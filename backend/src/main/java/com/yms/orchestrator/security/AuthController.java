package com.yms.orchestrator.security;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record AuthRequest(
            @JsonProperty("username") String username,
            @JsonProperty("password") String password) {
    }

    public record RefreshRequest(
            @JsonProperty("refreshToken") String refreshToken) {
    }

    public record AuthResponse(String accessToken, String refreshToken) {
    }

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    public AuthController(AuthenticationManager authenticationManager,
                          JwtService jwtService,
                          UserDetailsService userDetailsService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody AuthRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        String access = jwtService.generateAccessToken(authentication.getName(), roles);
        String refresh = jwtService.generateRefreshToken(authentication.getName());
        return new AuthResponse(access, refresh);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@RequestBody RefreshRequest request) {
        String token = request.refreshToken();
        if (token == null || !jwtService.isRefreshTokenValid(token)) {
            throw new BadCredentialsException("Invalid refresh token");
        }
        String username = jwtService.extractUsername(token);
        UserDetails user = userDetailsService.loadUserByUsername(username);
        List<String> roles = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        String access = jwtService.generateAccessToken(username, roles);
        String refresh = jwtService.generateRefreshToken(username);
        return new AuthResponse(access, refresh);
    }
}
