package io.jessytsiriniaina.internalrequestmanagement.exception;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

public final class ErrorResponse {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private ErrorResponse() {}

    public static ResponseEntity<Map<String, Object>> entity(
            HttpStatus status, String error, String message, HttpServletRequest request) {
        return entity(status, error, message, request.getRequestURI());
    }

    public static ResponseEntity<Map<String, Object>> entity(
            HttpStatus status, String error, String message, String path) {
        return ResponseEntity.status(status).body(body(status, error, message, path));
    }

    public static Map<String, Object> body(HttpStatus status, String error, String message, String path) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        body.put("error", error);
        body.put("message", message == null ? "" : message);
        body.put("path", path == null ? "" : path);
        return body;
    }

    public static String json(HttpStatus status, String error, String message, String path) {
        try {
            return OBJECT_MAPPER.writeValueAsString(body(status, error, message, path));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize error response", ex);
        }
    }
}
