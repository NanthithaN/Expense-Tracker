package com.expensetracker.config;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public DataInitializer(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${ADMIN_EMAIL:}") String adminEmail,
            @Value("${ADMIN_PASSWORD:}") String adminPassword
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail == null ? "" : adminEmail.trim().toLowerCase();
        this.adminPassword = adminPassword == null ? "" : adminPassword;
    }

    @Override
    public void run(String... args) {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            return;
        }
        userRepository.findByEmailIgnoreCase(adminEmail).ifPresentOrElse(
                existing -> {
                    boolean changed = false;
                    if (existing.getRole() != Role.ADMIN) {
                        existing.setRole(Role.ADMIN);
                        changed = true;
                    }
                    if (!passwordEncoder.matches(adminPassword, existing.getPassword())) {
                        existing.setPassword(passwordEncoder.encode(adminPassword));
                        changed = true;
                    }
                    if (changed) {
                        userRepository.save(existing);
                    }
                },
                () -> userRepository.save(new User(
                        "Admin",
                        adminEmail,
                        passwordEncoder.encode(adminPassword),
                        Role.ADMIN
                ))
        );
    }
}
