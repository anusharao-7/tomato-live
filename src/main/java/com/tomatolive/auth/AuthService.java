
package com.tomatolive.auth;

import com.tomatolive.security.JwtService;
import com.tomatolive.user.User;
import com.tomatolive.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@Service
public class AuthService {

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

    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String role = request.role().trim().toUpperCase(Locale.ROOT);

        if (!role.equals("CUSTOMER")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Public registration is only available for customers"
            );
        }

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Email already registered"
            );
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(role);

        User saved = userRepository.save(user);
        String token = jwtService.generateToken(saved.getId(), saved.getRole());

        return new AuthResponse(
                saved.getId(), saved.getEmail(), saved.getRole(), token
        );
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid email or password"
                ));

        if (!user.isActive()
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Invalid email or password"
            );
        }

        String token = jwtService.generateToken(user.getId(), user.getRole());

        return new AuthResponse(
                user.getId(), user.getEmail(), user.getRole(), token
        );
    }
}
