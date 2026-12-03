package com.banking.system2.service;

import com.banking.system2.dto.AuthRequest;
import com.banking.system2.dto.AuthResponse;
import com.banking.system2.entity.User;
import com.banking.system2.repository.UserRepository;
import com.banking.system2.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AuthResponse login(AuthRequest request) {
        User user = userRepository.findByUsername(request.username().trim())
            .orElseThrow(() -> {
                log.warn("Failed login attempt for unknown username");
                return new BadCredentialsException("Invalid username or password");
            });

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            log.warn("Failed login attempt for username={}", user.getUsername());
            throw new BadCredentialsException("Invalid username or password");
        }

        String token = jwtService.generateToken(
            user.getUsername(),
            user.getRole().name(),
            user.getCustomerId()
        );
        log.info("Successful login for username={} role={}", user.getUsername(), user.getRole());

        return new AuthResponse(
            token,
            "Bearer",
            user.getUsername(),
            user.getRole().name(),
            user.getCustomerId()
        );
    }
}
