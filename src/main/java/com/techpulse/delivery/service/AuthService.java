package com.techpulse.delivery.service;

import java.util.Locale;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.techpulse.delivery.dto.AuthRequest;
import com.techpulse.delivery.dto.AuthResponse;
import com.techpulse.delivery.dto.RegisterRequest;
import com.techpulse.delivery.exception.BadRequestException;
import com.techpulse.delivery.exception.ConflictException;
import com.techpulse.delivery.exception.ResourceNotFoundException;
import com.techpulse.delivery.model.User;
import com.techpulse.delivery.repository.UserRepository;
import com.techpulse.delivery.security.JwtUtil;

@Service
public class AuthService {

    private static final Logger logger = LogManager.getLogger(AuthService.class);
    private static final Set<String> SELF_REGISTRATION_ROLES = Set.of("READER", "CONTRIBUTOR");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.authenticationManager = authenticationManager;
    }

    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        logger.info("Registration attempt for email: {}", normalizedEmail);

        if (userRepository.findByEmail(normalizedEmail).isPresent()) {
            logger.warn("Registration failed — email already exists: {}", normalizedEmail);
            throw new ConflictException("Email already registered: " + normalizedEmail);
        }

        String requestedRole = (request.getRole() != null && !request.getRole().isBlank())
            ? request.getRole().trim().toUpperCase(Locale.ROOT)
            : "READER";

        if (!SELF_REGISTRATION_ROLES.contains(requestedRole)) {
            logger.warn("Rejected registration with disallowed role '{}' for {}", requestedRole, normalizedEmail);
            throw new BadRequestException("Invalid role for registration. Allowed roles: READER, CONTRIBUTOR");
        }

        User user = new User();
        user.setUsername(request.getUsername().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(requestedRole);

        userRepository.save(user);
        logger.info("User registered successfully: {} with role: {}", normalizedEmail, requestedRole);

        String token = jwtUtil.generateToken(user);
        return new AuthResponse(token, requestedRole, "Registration successful");
    }

    public AuthResponse login(AuthRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        logger.info("Login attempt for email: {}", normalizedEmail);

        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword()));
        } catch (AuthenticationException e) {
            logger.warn("Login failed for email: {}", normalizedEmail);
            throw e;
        }

        User user = userRepository.findByEmail(normalizedEmail)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String token = jwtUtil.generateToken(user);
        logger.info("Login successful for email: {}", normalizedEmail);

        return new AuthResponse(token, user.getRole(), "Login successful");
    }
}
