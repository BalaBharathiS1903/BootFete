package com.bhc.bootfeet;

import com.bhc.bootfeet.config.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void unexpectedFailuresReturnOnlyGenericError() {
        var response = handler.handleGeneric(new IllegalStateException("internal diagnostic"));
        assertEquals(500, response.getStatusCode().value());
        assertEquals(Map.of("error", "Internal server error"), response.getBody());
    }

    @Test
    void closedStreamDoesNotTriggerASecondWrite() {
        assertDoesNotThrow(() -> handler.handleUnusableResponse(new AsyncRequestNotUsableException("stream closed")));
    }
}
