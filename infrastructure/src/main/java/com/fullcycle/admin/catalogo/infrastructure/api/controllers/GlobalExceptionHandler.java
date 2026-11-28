package com.fullcycle.admin.catalogo.infrastructure.api.controllers;

import com.fullcycle.admin.catalogo.domain.exceptions.DomainException;
import com.fullcycle.admin.catalogo.domain.exceptions.NotFoundException;
import com.fullcycle.admin.catalogo.domain.validation.Error;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tools.jackson.databind.exc.InvalidFormatException;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(value = NotFoundException.class)
    public ResponseEntity<ApiError> handleNotFoundException(final NotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.from(ex));
    }

    @ExceptionHandler(value = DomainException.class)
    public ResponseEntity<ApiError> handleDomainException(final DomainException ex) {
        return ResponseEntity.unprocessableContent().body(ApiError.from(ex));
    }

    @ExceptionHandler(value = HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleHttpMessageNotReadableException(final HttpMessageNotReadableException ex) {
        final var invalidFormat = findCause(ex, InvalidFormatException.class);
        if (invalidFormat != null && invalidFormat.getTargetType() != null && invalidFormat.getTargetType().isEnum()) {
            final var fieldName = extractFieldName(invalidFormat);
            final var enumConstants = invalidFormat.getTargetType().getEnumConstants();
            final var acceptedValues = enumConstants == null
                    ? ""
                    : Arrays.stream(enumConstants)
                            .map(String::valueOf)
                            .collect(Collectors.joining(", "));
            final var errorMessage = fieldName != null
                    ? "'%s' has an invalid value; accepted values: %s".formatted(fieldName, acceptedValues)
                    : "Invalid enum value; accepted values: %s".formatted(acceptedValues);

            return ResponseEntity.badRequest().body(new ApiError(errorMessage, List.of(new Error(errorMessage))));
        }

        final var genericMessage = "Malformed or unreadable JSON request body";
        return ResponseEntity.badRequest().body(new ApiError(genericMessage, List.of(new Error(genericMessage))));
    }

    private static <T extends Throwable> T findCause(final Throwable throwable, final Class<T> type) {
        Throwable current = throwable;
        while (current != null) {
            if (type.isInstance(current)) {
                return type.cast(current);
            }
            current = current.getCause();
        }
        return null;
    }

    private static String extractFieldName(final InvalidFormatException ex) {
        final var path = ex.getPath();
        if (path == null || path.isEmpty()) {
            return null;
        }
        final var lastRef = path.get(path.size() - 1);
        return lastRef != null ? lastRef.getPropertyName() : null;
    }

    public record ApiError(String message, List<Error> errors) {
        static ApiError from(final DomainException ex) {
            return new ApiError(ex.getMessage(), ex.getErrors());
        }
    }
}
