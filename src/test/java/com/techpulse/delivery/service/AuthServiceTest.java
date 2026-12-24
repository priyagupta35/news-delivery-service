package com.techpulse.delivery.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.techpulse.delivery.dto.AuthRequest;
import com.techpulse.delivery.dto.AuthResponse;
import com.techpulse.delivery.dto.RegisterRequest;
import com.techpulse.delivery.exception.BadRequestException;
import com.techpulse.delivery.exception.ConflictException;
import com.techpulse.delivery.model.User;
import com.techpulse.delivery.repository.UserRepository;
import com.techpulse.delivery.security.JwtUtil;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthenticationManager authenticationManager;

    private PasswordEncoder passwordEncoder;
    private JwtUtil jwtUtil;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "unit-test-secret-key-minimum-32-characters-long");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 3600000L);
        ReflectionTestUtils.invokeMethod(jwtUtil, "init");
        authService = new AuthService(userRepository, passwordEncoder, jwtUtil, authenticationManager);
    }

    @Test
    void registersContributorWithBcryptHashAndJwt() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("Priya");
        req.setEmail("Priya@TechPulse.dev");
        req.setPassword("StrongPass123!");
        req.setRole("contributor");

        when(userRepository.findByEmail("priya@techpulse.dev")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authService.register(req);

        assertEquals("CONTRIBUTOR", response.getRole());
        assertNotNull(response.getToken());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("priya@techpulse.dev", saved.getEmail());
        assertTrueMatchesBcrypt("StrongPass123!", saved.getPassword());
    }

    @Test
    void rejectsAdminSelfRegistrationAndDuplicateEmail() {
        RegisterRequest adminReq = new RegisterRequest();
        adminReq.setUsername("Hacker");
        adminReq.setEmail("hacker@example.com");
        adminReq.setPassword("StrongPass123!");
        adminReq.setRole("ADMIN");

        when(userRepository.findByEmail("hacker@example.com")).thenReturn(Optional.empty());
        assertThrows(BadRequestException.class, () -> authService.register(adminReq));
        verify(userRepository, never()).save(any());

        RegisterRequest dupReq = new RegisterRequest();
        dupReq.setUsername("Existing");
        dupReq.setEmail("existing@example.com");
        dupReq.setPassword("StrongPass123!");
        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(new User()));
        assertThrows(ConflictException.class, () -> authService.register(dupReq));
    }

    @Test
    void loginReturnsTokenOrPropagatesBadCredentials() {
        User user = new User("Priya", "priya@techpulse.dev", passwordEncoder.encode("secret1234"), "READER");
        when(userRepository.findByEmail("priya@techpulse.dev")).thenReturn(Optional.of(user));

        AuthResponse response = authService.login(new AuthRequest("priya@techpulse.dev", "secret1234"));
        assertEquals("READER", response.getRole());
        assertNotNull(response.getToken());

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
            .thenThrow(new BadCredentialsException("Bad credentials"));
        assertThrows(BadCredentialsException.class,
            () -> authService.login(new AuthRequest("priya@techpulse.dev", "wrong")));
    }

    private void assertTrueMatchesBcrypt(String raw, String encoded) {
        if (!passwordEncoder.matches(raw, encoded)) {
            throw new AssertionError("Password was not BCrypt-encoded");
        }
    }
}
