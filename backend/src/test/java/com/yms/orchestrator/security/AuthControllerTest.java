package com.yms.orchestrator.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    AuthenticationManager authenticationManager;

    @Mock
    JwtService jwtService;

    @Mock
    UserDetailsService userDetailsService;

    AuthController controller;

    @BeforeEach
    void setUp() {
        controller = new AuthController(authenticationManager, jwtService, userDetailsService);
    }

    @Test
    void loginReturnsAccessAndRefreshTokens() {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken("admin", null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        when(authenticationManager.authenticate(any())).thenReturn(auth);
        when(jwtService.generateAccessToken(eq("admin"), anyList())).thenReturn("access-token");
        when(jwtService.generateRefreshToken("admin")).thenReturn("refresh-token");

        AuthController.AuthResponse response =
                controller.login(new AuthController.AuthRequest("admin", "password"));

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
    }

    @Test
    void refreshReturnsNewTokensForValidRefreshToken() {
        when(jwtService.isRefreshTokenValid("refresh-token")).thenReturn(true);
        when(jwtService.extractUsername("refresh-token")).thenReturn("admin");
        UserDetails user = User.withUsername("admin").password("x").roles("ADMIN").build();
        when(userDetailsService.loadUserByUsername("admin")).thenReturn(user);
        when(jwtService.generateAccessToken(eq("admin"), anyList())).thenReturn("new-access");
        when(jwtService.generateRefreshToken("admin")).thenReturn("new-refresh");

        AuthController.AuthResponse response =
                controller.refresh(new AuthController.RefreshRequest("refresh-token"));

        assertThat(response.accessToken()).isEqualTo("new-access");
        assertThat(response.refreshToken()).isEqualTo("new-refresh");
    }

    @Test
    void refreshRejectsInvalidRefreshToken() {
        when(jwtService.isRefreshTokenValid("bad-token")).thenReturn(false);

        assertThatThrownBy(() -> controller.refresh(new AuthController.RefreshRequest("bad-token")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void refreshRejectsNullToken() {
        assertThatThrownBy(() -> controller.refresh(new AuthController.RefreshRequest(null)))
                .isInstanceOf(BadCredentialsException.class);
    }
}
