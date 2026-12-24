package com.ecommerce.platform.common;

import com.ecommerce.platform.common.error.GlobalExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void access_denied_returns_403_instead_of_500() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/users/1/unflag");

        var response = handler.handleAccessDenied(new AccessDeniedException("Denied"), request);

        assertEquals(403, response.getStatusCode().value());
        assertEquals("Forbidden", response.getBody().message());
    }

    @Test
    void max_upload_size_exceeded_returns_413() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/images/upload");

        var response = handler.handleMaxUploadSize(new MaxUploadSizeExceededException(5_242_880L), request);

        assertEquals(413, response.getStatusCode().value());
    }

    @Test
    void data_integrity_violation_returns_409() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/auth/signup");

        var response = handler.handleDataIntegrity(new DataIntegrityViolationException("duplicate"), request);

        assertEquals(409, response.getStatusCode().value());
    }
}
