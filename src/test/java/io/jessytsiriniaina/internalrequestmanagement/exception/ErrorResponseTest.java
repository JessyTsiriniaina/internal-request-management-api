package io.jessytsiriniaina.internalrequestmanagement.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ErrorResponseTest {

    @Test
    void json_escapesControlCharacters() throws Exception {
        String message = "line\r\n\t\"quote\"\\";

        String json = ErrorResponse.json(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message, "/api/test");

        assertFalse(json.contains("\r"));
        assertFalse(json.contains("\t"));
        assertTrue(json.contains("\\r"));
        assertTrue(json.contains("\\t"));
        JsonNode node = new ObjectMapper().readTree(json);
        assertEquals(message, node.get("message").asText());
        assertEquals("BAD_REQUEST", node.get("error").asText());
        assertEquals("/api/test", node.get("path").asText());
        assertEquals(400, node.get("status").asInt());
        assertFalse(node.get("timestamp").asText().isBlank());
    }
}
