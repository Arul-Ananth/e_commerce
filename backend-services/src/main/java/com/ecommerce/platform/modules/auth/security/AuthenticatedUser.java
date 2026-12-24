package com.ecommerce.platform.modules.auth.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public record AuthenticatedUser(
        Long id,
        String email,
        String displayName,
        List<String> roles,
        BigDecimal userDiscountPercentage,
        LocalDate userDiscountStartDate,
        LocalDate userDiscountEndDate,
        boolean enabled,
        boolean accountNonLocked
) implements UserDetails {

    public AuthenticatedUser {
        roles = roles == null ? List.of() : List.copyOf(roles);
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public List<String> getRoles() {
        return roles;
    }

    public BigDecimal getUserDiscountPercentage() {
        return userDiscountPercentage;
    }

    public LocalDate getUserDiscountStartDate() {
        return userDiscountStartDate;
    }

    public LocalDate getUserDiscountEndDate() {
        return userDiscountEndDate;
    }

    public boolean hasRole(String roleName) {
        return roles.stream().anyMatch(roleName::equals);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream()
                .map(SimpleGrantedAuthority::new)
                .toList();
    }

    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountNonLocked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
