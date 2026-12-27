package com.expensetracker.exception;

import com.expensetracker.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private HttpServletRequest req() {
        HttpServletRequest r = mock(HttpServletRequest.class);
        when(r.getRequestURI()).thenReturn("/api/test");
        return r;
    }

    @Test
    void mapsAllExceptionTypesToProperStatusCodes() {
        ResponseEntity<ApiErrorResponse> bad = handler.handleBadRequest(new BadRequestException("bad"), req());
        assertEquals(400, bad.getStatusCode().value());

        ResponseEntity<ApiErrorResponse> unauth = handler.handleAuth(new BadCredentialsException("bad"), req());
        assertEquals(401, unauth.getStatusCode().value());

        ResponseEntity<ApiErrorResponse> forb1 = handler.handleForbidden(new ForbiddenAccessException("no"), req());
        assertEquals(403, forb1.getStatusCode().value());

        ResponseEntity<ApiErrorResponse> forb2 = handler.handleForbidden(new AccessDeniedException("no"), req());
        assertEquals(403, forb2.getStatusCode().value());

        ResponseEntity<ApiErrorResponse> nf = handler.handleNotFound(new ResourceNotFoundException("missing"), req());
        assertEquals(404, nf.getStatusCode().value());

        ResponseEntity<ApiErrorResponse> c1 = handler.handleConflict(new ConflictException("dup"), req());
        assertEquals(409, c1.getStatusCode().value());

        ResponseEntity<ApiErrorResponse> c2 = handler.handleConflict(new DataIntegrityViolationException("fk"), req());
        assertEquals(409, c2.getStatusCode().value());

        ResponseEntity<ApiErrorResponse> err = handler.handleUnexpected(new RuntimeException("boom"), req());
        assertEquals(500, err.getStatusCode().value());
    }
}
