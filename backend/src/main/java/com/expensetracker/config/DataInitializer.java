package com.expensetracker.config;

import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Ensures the admin account (admin@gmail.com / admin@123) exists in the database on startup
 * with a BCrypt-hashed password and ADMIN role, regardless of .env seed overrides.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final String ADMIN_EMAIL = "admin@gmail.com";
    private static final String ADMIN_PASSWORD = "admin@123";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        userRepository.findByEmailIgnoreCase(ADMIN_EMAIL).ifPresentOrElse(
                existing -> {
                    boolean changed = false;
                    if (existing.getRole() != Role.ADMIN) {
                        existing.setRole(Role.ADMIN);
                        changed = true;
                    }
                    if (!passwordEncoder.matches(ADMIN_PASSWORD, existing.getPassword())) {
                        existing.setPassword(passwordEncoder.encode(ADMIN_PASSWORD));
                        changed = true;
                    }
                    if (changed) {
                        userRepository.save(existing);
                    }
                },
                () -> userRepository.save(new User(
                        "Admin",
                        ADMIN_EMAIL,
                        passwordEncoder.encode(ADMIN_PASSWORD),
                        Role.ADMIN
                ))
        );
    }
}
