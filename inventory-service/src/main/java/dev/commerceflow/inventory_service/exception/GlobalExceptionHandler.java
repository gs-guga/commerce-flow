
package dev.commerceflow.inventory_service.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleProductNotFound(
            ProductNotFoundException exception
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "Product not found",
                exception.getMessage(),
                "product-not-found"
        );
    }

    @ExceptionHandler(InventoryItemNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleInventoryItemNotFound(
            InventoryItemNotFoundException exception
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "Inventory item not found",
                "Inventory item was not found.",
                "inventory-item-not-found"
        );
    }

    @ExceptionHandler(InventoryReservationNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleReservationNotFound(
            InventoryReservationNotFoundException exception
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "Reservation not found",
                "Inventory reservation was not found.",
                "reservation-not-found"
        );
    }

    @ExceptionHandler(InsufficientInventoryException.class)
    public ResponseEntity<ProblemDetail> handleInsufficientInventory(
            InsufficientInventoryException exception
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "Insufficient inventory",
                exception.getMessage(),
                "insufficient-inventory"
        );
    }

    @ExceptionHandler(InvalidReservationException.class)
    public ResponseEntity<ProblemDetail> handleInvalidReservation(
            InvalidReservationException exception
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "Invalid reservation",
                exception.getMessage(),
                "invalid-reservation"
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(
            MethodArgumentNotValidException exception
    ) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "One or more request fields contain invalid values."
        );

        detail.setTitle("Validation failed");
        detail.setType(URI.create(
                "https://commerceflow.dev/errors/validation"
        ));

        List<Map<String, String>> errors = exception.getBindingResult()
                .getAllErrors()
                .stream()
                .map(error -> Map.of(
                        "field",
                        error instanceof FieldError fieldError
                                ? fieldError.getField()
                                : "request",
                        "message",
                        Objects.requireNonNullElse(
                                error.getDefaultMessage(),
                                "Invalid value"
                        )
                ))
                .toList();

        detail.setProperty("errors", errors);

        return response(detail);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
            ConstraintViolationException exception
    ) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "One or more request parameters contain invalid values."
        );

        detail.setTitle("Validation failed");
        detail.setType(URI.create(
                "https://commerceflow.dev/errors/validation"
        ));

        List<Map<String, String>> errors = exception
                .getConstraintViolations()
                .stream()
                .map(this::toValidationError)
                .toList();

        detail.setProperty("errors", errors);

        return response(detail);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleMalformedRequest(
            HttpMessageNotReadableException exception
    ) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "Invalid request body",
                "Request body is malformed or contains unsupported values.",
                "invalid-request-body"
        );
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ProblemDetail> handleMissingHeader(
            MissingRequestHeaderException exception
    ) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "Required header missing",
                "A required request header is missing: "
                        + exception.getHeaderName(),
                "missing-request-header"
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleInvalidParameter(
            MethodArgumentTypeMismatchException exception
    ) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "Invalid request parameter",
                "One or more request parameters have an invalid format.",
                "invalid-request-parameter"
        );
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException exception
    ) {
        return problem(
                HttpStatus.METHOD_NOT_ALLOWED,
                "Method not allowed",
                "The HTTP method is not supported for this resource.",
                "method-not-allowed"
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrity(
            DataIntegrityViolationException exception
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "Data conflict",
                "The operation conflicts with an existing data constraint.",
                "data-conflict"
        );
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<ProblemDetail> handleConcurrencyFailure(
            ConcurrencyFailureException exception
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "Concurrent update conflict",
                "A concurrent inventory update was detected. Retry using the same Idempotency-Key.",
                "concurrency-conflict"
        );
    }


    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleResponseStatus(
            ResponseStatusException exception
    ) {
        HttpStatusCode status = exception.getStatusCode();

        HttpStatus resolvedStatus = HttpStatus.resolve(status.value());

        String title = resolvedStatus != null
                ? resolvedStatus.getReasonPhrase()
                : "Request rejected";

        String message = switch (status.value()) {
            case 400 -> "The request contains invalid data.";
            case 404 -> "The requested resource was not found.";
            case 409 -> "The request conflicts with the current resource state.";
            case 502, 503 -> "A required service is temporarily unavailable.";
            default -> "The request could not be processed.";
        };

        return problem(
                status,
                title,
                message,
                "request-rejected"
        );
    }


    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpectedException(
            Exception exception
    ) {
        return problem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal server error",
                "An unexpected internal error occurred.",
                "internal-server-error"
        );
    }

    private Map<String, String> toValidationError(
            ConstraintViolation<?> violation
    ) {
        return Map.of(
                "field",
                violation.getPropertyPath().toString(),
                "message",
                violation.getMessage()
        );
    }

    private ResponseEntity<ProblemDetail> problem(
            HttpStatusCode status,
            String title,
            String detail,
            String errorType
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                status,
                detail
        );

        problem.setTitle(title);
        problem.setType(URI.create(
                "https://commerceflow.dev/errors/" + errorType
        ));

        return response(problem);
    }

    private ResponseEntity<ProblemDetail> response(
            ProblemDetail problem
    ) {
        return ResponseEntity
                .status(problem.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
