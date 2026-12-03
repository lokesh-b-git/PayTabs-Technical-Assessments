package com.banking.system1.controller;

import com.banking.system1.dto.GatewayTransactionResponse;
import com.banking.system1.service.System2UnavailableException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<GatewayTransactionResponse> handleValidationErrors(
            MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(GatewayTransactionResponse.validationError(errors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<GatewayTransactionResponse> handleUnreadableBody(
            HttpMessageNotReadableException ex) {
        Map<String, String> errors = Map.of("request", "Malformed or missing JSON request body");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(GatewayTransactionResponse.validationError(errors));
    }

    @ExceptionHandler(System2UnavailableException.class)
    public ResponseEntity<GatewayTransactionResponse> handleSystem2Unavailable(
            System2UnavailableException ex) {
        return ResponseEntity.status(ex.getHttpStatus())
            .body(GatewayTransactionResponse.error(ex.getErrorCode(), ex.getMessage()));
    }
}
