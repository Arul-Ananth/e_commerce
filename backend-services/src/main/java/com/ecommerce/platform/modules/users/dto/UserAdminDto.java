package com.ecommerce.platform.modules.users.dto;

import com.ecommerce.platform.modules.users.model.Role;
import com.ecommerce.platform.modules.users.model.User;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record UserAdminDto(
        Long id,
        String email,
        String username,
        List<String> roles,
        boolean flagged,
        BigDecimal userDiscountPercentage,
        LocalDate userDiscountStartDate,
        LocalDate userDiscountEndDate
) {
    public static UserAdminDto from(User user) {
        return new UserAdminDto(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRoles().stream().map(Role::getName).toList(),
                user.isFlagged(),
                user.getUserDiscountPercentage(),
                user.getUserDiscountStartDate(),
                user.getUserDiscountEndDate()
        );
    }
}
