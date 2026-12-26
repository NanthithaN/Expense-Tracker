package com.expensetracker.service;

import com.expensetracker.dto.AuthDtos.LoginRequest;
import com.expensetracker.dto.AuthDtos.LoginResponse;
import com.expensetracker.dto.AuthDtos.RegisterRequest;
import com.expensetracker.dto.AuthDtos.UserInfo;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(), request.password())
        );
        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        String token = jwtService.generateToken(principal);
        User user = userRepository.findById(principal.getId()).orElse(null);
        Long assignedCatId = (user != null && user.getAssignedCategory() != null) ? user.getAssignedCategory().getId() : null;
        String assignedCatName = (user != null && user.getAssignedCategory() != null) ? user.getAssignedCategory().getName() : null;
        return new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                new UserInfo(principal.getId(), principal.getName(), principal.getEmail(), principal.getRole(), assignedCatId, assignedCatName)
        );
    }

    @Transactional
    public LoginResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }
        User user = new User(
                request.name().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                Role.USER
        );
        user = userRepository.save(user);
        CustomUserDetails principal = new CustomUserDetails(user);
        String token = jwtService.generateToken(principal);
        return new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                new UserInfo(principal.getId(), principal.getName(), principal.getEmail(), principal.getRole(), null, null)
        );
    }
}
