package io.jessytsiriniaina.internalrequestmanagement.security;

import io.jessytsiriniaina.internalrequestmanagement.exception.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

@Component
public class SecurityExceptionHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        String message = authException.getMessage() != null ? authException.getMessage() : "Authentication required";
        writeError(response, request, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        String message = accessDeniedException.getMessage() != null ? accessDeniedException.getMessage() : "Access denied";
        writeError(response, request, HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    private void writeError(HttpServletResponse response, HttpServletRequest request,
                            HttpStatus status, String error, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(ErrorResponse.json(status, error, message, request.getRequestURI()));
    }
}
