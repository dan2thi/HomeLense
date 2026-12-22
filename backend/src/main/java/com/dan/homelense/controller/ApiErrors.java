package com.dan.homelense.controller;

import java.util.Map;
import java.util.Objects;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> handle(ResponseStatusException error) {
        String message = Objects.toString(error.getReason(), "Refresh to see the latest data.");
        return ResponseEntity.status(error.getStatusCode()).body(Map.of("message", message));
    }
}
