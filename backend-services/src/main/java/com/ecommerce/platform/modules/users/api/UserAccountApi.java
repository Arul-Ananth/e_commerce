package com.ecommerce.platform.modules.users.api;

import com.ecommerce.platform.modules.users.dto.UserAdminDto;
import com.ecommerce.platform.modules.users.model.Role;
import com.ecommerce.platform.modules.users.model.User;
import com.ecommerce.platform.modules.users.repository.RoleRepository;
import com.ecommerce.platform.modules.users.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Set;

@Service
public class UserAccountApi {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserAccountApi(UserRepository userRepository,
                          RoleRepository roleRepository,
                          PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserIdentity registerUser(UserRegistrationRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        User saved = createUserWithRole(request, normalizedEmail, normalizedEmail.split("@")[0], "ROLE_USER");
        return toIdentity(saved);
    }

    @Transactional(readOnly = true)
    public UserIdentity loadByEmailForLogin(String email) {
        String normalizedEmail = normalizeEmail(email);
        return userRepository.findByEmailWithRoles(normalizedEmail)
                .map(this::toIdentity)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
    }

    @Transactional
    public UserAdminDto createManager(UserRegistrationRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        User saved = createUserWithRole(request, normalizedEmail, "Manager", "ROLE_MANAGER");
        return UserAdminDto.from(saved);
    }

    public boolean passwordMatches(String rawPassword, UserIdentity identity) {
        return passwordEncoder.matches(rawPassword, identity.passwordHash());
    }

    private User createUserWithRole(UserRegistrationRequest request,
                                    String normalizedEmail,
                                    String fallbackDisplayName,
                                    String roleName) {
        validateRegistration(normalizedEmail, request.password());
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setDisplayName(resolveDisplayName(request, fallbackDisplayName));
        user.setRoles(Set.of(getRole(roleName)));

        return userRepository.save(user);
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private void validateRegistration(String email, String password) {
        if (email.isBlank() || password == null || password.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email and password are required");
        }
    }

    private Role getRole(String roleName) {
        return roleRepository.findByName(roleName)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Role '" + roleName + "' is not found"));
    }

    private String resolveDisplayName(UserRegistrationRequest request, String fallback) {
        if (request.displayName() != null && !request.displayName().isBlank()) {
            return request.displayName();
        }
        return fallback;
    }

    private UserIdentity toIdentity(User user) {
        return new UserIdentity(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getPassword(),
                user.getRoles().stream().map(Role::getName).toList(),
                user.isEnabled(),
                !user.isFlagged(),
                user.getUserDiscountPercentage(),
                user.getUserDiscountStartDate(),
                user.getUserDiscountEndDate()
        );
    }
}
