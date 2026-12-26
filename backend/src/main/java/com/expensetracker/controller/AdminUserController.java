package com.expensetracker.controller;

import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CustomUserDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserController(
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public record AdminUserResponse(
            Long id,
            String name,
            String email,
            Role role,
            Long assignedCategoryId,
            String assignedCategoryName,
            Instant createdAt
    ) {}

    public record CreateUserRequest(
            @NotBlank String name,
            @NotBlank @Email String email,
            @NotBlank String password,
            Role role,
            Long assignedCategoryId
    ) {}

    public record UpdateUserRequest(
            String name,
            Role role,
            Long assignedCategoryId
    ) {}

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<List<AdminUserResponse>> listUsers() {
        return ResponseEntity.ok(userRepository.findAll().stream().map(this::toResponse).toList());
    }

    @PostMapping
    @Transactional
    public ResponseEntity<AdminUserResponse> createUser(@Valid @RequestBody CreateUserRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("User with this email already exists");
        }
        Role role = req.role() != null ? req.role() : Role.USER;
        User user = new User(req.name().trim(), email, passwordEncoder.encode(req.password()), role);
        if (req.assignedCategoryId() != null) {
            Category cat = categoryRepository.findById(req.assignedCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + req.assignedCategoryId()));
            if (cat.getParent() != null) {
                throw new BadRequestException("Users can only be assigned to main categories, not sub-categories");
            }
            user.setAssignedCategory(cat);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(userRepository.save(user)));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<AdminUserResponse> updateUser(@PathVariable Long id, @RequestBody UpdateUserRequest req) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
        if (req.name() != null && !req.name().isBlank()) {
            user.setName(req.name().trim());
        }
        if (req.role() != null) {
            user.setRole(req.role());
        }
        if (req.assignedCategoryId() != null) {
            Category cat = categoryRepository.findById(req.assignedCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + req.assignedCategoryId()));
            if (cat.getParent() != null) {
                throw new BadRequestException("Users can only be assigned to main categories, not sub-categories");
            }
            user.setAssignedCategory(cat);
        } else {
            user.setAssignedCategory(null);
        }
        return ResponseEntity.ok(toResponse(userRepository.save(user)));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteUser(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id
    ) {
        if (principal.getId().equals(id)) {
            throw new BadRequestException("Admin cannot delete their own account");
        }
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
        if (user.getAssignedCategory() != null) {
            Long catId = user.getAssignedCategory().getId();
            if (!userRepository.existsByAssignedCategoryIdAndIdNot(catId, id)) {
                throw new ConflictException(
                        "Cannot delete user: assign another user to category '"
                                + user.getAssignedCategory().getName() + "' first"
                );
            }
        }
        userRepository.delete(user);
        return ResponseEntity.noContent().build();
    }

    private AdminUserResponse toResponse(User u) {
        Category cat = u.getAssignedCategory();
        return new AdminUserResponse(
                u.getId(),
                u.getName(),
                u.getEmail(),
                u.getRole(),
                cat != null ? cat.getId() : null,
                cat != null ? cat.getName() : null,
                u.getCreatedAt()
        );
    }
}
