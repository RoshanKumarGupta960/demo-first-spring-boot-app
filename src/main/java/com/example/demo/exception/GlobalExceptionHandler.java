package com.example.demo.exception;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * GlobalExceptionHandler - Centralized REST exception handling
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @Data
    @Builder
    public static class ErrorResponse {
        private String errorId;
        private String message;
        private String errorCode;
        private HttpStatus status;
        private LocalDateTime timestamp;
        private String path;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(
            IllegalArgumentException ex,
            jakarta.servlet.http.HttpServletRequest request) {
        
        log.warn("Illegal argument exception: {}", ex.getMessage());

        ErrorResponse errorResponse = ErrorResponse.builder()
            .errorId(UUID.randomUUID().toString())
            .message(ex.getMessage())
            .errorCode("INVALID_ARGUMENT")
            .status(HttpStatus.BAD_REQUEST)
            .timestamp(LocalDateTime.now())
            .path(request.getRequestURI())
            .build();

        return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleRuntimeException(
            RuntimeException ex,
            jakarta.servlet.http.HttpServletRequest request) {
        
        log.error("Runtime exception occurred: {}", ex.getMessage(), ex);

        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        String errorCode = "INTERNAL_SERVER_ERROR";

        // Determine status based on exception message
        if (ex.getMessage() != null && ex.getMessage().contains("not found")) {
            status = HttpStatus.NOT_FOUND;
            errorCode = "NOT_FOUND";
        } else if (ex.getMessage() != null && ex.getMessage().contains("temporarily unavailable")) {
            status = HttpStatus.SERVICE_UNAVAILABLE;
            errorCode = "SERVICE_UNAVAILABLE";
        }

        ErrorResponse errorResponse = ErrorResponse.builder()
            .errorId(UUID.randomUUID().toString())
            .message(ex.getMessage())
            .errorCode(errorCode)
            .status(status)
            .timestamp(LocalDateTime.now())
            .path(request.getRequestURI())
            .build();

        return new ResponseEntity<>(errorResponse, status);
    }

    @ExceptionHandler(java.io.IOException.class)
    public ResponseEntity<ErrorResponse> handleIOException(
            java.io.IOException ex,
            jakarta.servlet.http.HttpServletRequest request) {
        
        log.error("IO exception occurred: {}", ex.getMessage(), ex);

        ErrorResponse errorResponse = ErrorResponse.builder()
            .errorId(UUID.randomUUID().toString())
            .message("Communication error occurred")
            .errorCode("IO_ERROR")
            .status(HttpStatus.SERVICE_UNAVAILABLE)
            .timestamp(LocalDateTime.now())
            .path(request.getRequestURI())
            .build();

        return new ResponseEntity<>(errorResponse, HttpStatus.SERVICE_UNAVAILABLE);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(
            Exception ex,
            jakarta.servlet.http.HttpServletRequest request) {
        
        log.error("Unexpected exception occurred: {}", ex.getMessage(), ex);

        ErrorResponse errorResponse = ErrorResponse.builder()
            .errorId(UUID.randomUUID().toString())
            .message("An unexpected error occurred")
            .errorCode("INTERNAL_ERROR")
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .timestamp(LocalDateTime.now())
            .path(request.getRequestURI())
            .build();

        return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
