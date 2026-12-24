package com.ecommerce.platform.auth;

import com.ecommerce.platform.modules.auth.security.AuthenticatedUser;
import com.ecommerce.platform.modules.auth.security.JwtService;
import com.ecommerce.platform.modules.auth.service.AuthService;
import com.ecommerce.platform.modules.users.api.UserAccountApi;
import com.ecommerce.platform.modules.users.api.UserIdentity;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    @Test
    void login_returns_401_for_wrong_password_even_when_account_is_locked() {
        JwtService jwtService = mock(JwtService.class);
        UserAccountApi userAccountApi = mock(UserAccountApi.class);
        UserIdentity lockedUser = new UserIdentity(
                1L, "locked@example.com", "Locked", "hash", List.of("ROLE_USER"),
                true, false, BigDecimal.ZERO, null, null
        );
        when(userAccountApi.loadByEmailForLogin("locked@example.com")).thenReturn(lockedUser);
        when(userAccountApi.passwordMatches("wrong-password", lockedUser)).thenReturn(false);

        AuthService authService = new AuthService(jwtService, userAccountApi);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> authService.login("locked@example.com", "wrong-password")
        );
        assertEquals(401, ex.getStatusCode().value());
    }

    @Test
    void jwt_round_trip_preserves_decimal_and_local_date_claims() {
        JwtService jwtService = new JwtService("0123456789abcdef0123456789abcdef", 60_000L);
        UserIdentity identity = new UserIdentity(
                42L,
                "user@example.com",
                "Alice",
                "hash",
                List.of("ROLE_USER", "ROLE_EMPLOYEE"),
                true,
                true,
                new BigDecimal("12.50"),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31)
        );

        String token = jwtService.generateToken(identity);
        AuthenticatedUser parsed = jwtService.toAuthenticatedUser(jwtService.parseToken(token).getPayload());

        assertEquals(42L, parsed.getId());
        assertEquals("user@example.com", parsed.getEmail());
        assertEquals(new BigDecimal("12.50"), parsed.getUserDiscountPercentage());
        assertEquals(LocalDate.of(2026, 1, 1), parsed.getUserDiscountStartDate());
        assertEquals(LocalDate.of(2026, 12, 31), parsed.getUserDiscountEndDate());
    }
}
