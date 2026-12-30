package com.reverde.volunteer.exception;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(DomainNotFoundException.class)
    ProblemDetail notFound(DomainNotFoundException ex) { return problem(HttpStatus.NOT_FOUND, "Not found", ex.getMessage()); }
    @ExceptionHandler(DomainConflictException.class)
    ProblemDetail conflict(DomainConflictException ex) { return problem(HttpStatus.CONFLICT, "Conflict", ex.getMessage()); }
    @ExceptionHandler(DependencyUnavailableException.class)
    ProblemDetail unavailable(DependencyUnavailableException ex) { return problem(HttpStatus.SERVICE_UNAVAILABLE, "Dependency unavailable", ex.getMessage()); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integrity(DataIntegrityViolationException ex) { return problem(HttpStatus.CONFLICT, "Conflict", "The request conflicts with an existing record."); }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        ProblemDetail detail = problem(HttpStatus.BAD_REQUEST, "Validation failed", "One or more fields are invalid.");
        detail.setProperty("errors", errors); return detail;
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail badRequest(Exception ex) { return problem(HttpStatus.BAD_REQUEST, "Bad request", "Malformed JSON or invalid query parameter."); }
    /** 401 and 403 from VolunteerCaller, unknown path 404, wrong method 405, wrong content type 415. */
    @ExceptionHandler({ErrorResponseException.class, HttpRequestMethodNotSupportedException.class,
        HttpMediaTypeNotSupportedException.class, NoResourceFoundException.class})
    ResponseEntity<ProblemDetail> web(Exception ex) {
        ErrorResponse error = (ErrorResponse) ex;
        HttpStatus status = HttpStatus.valueOf(error.getStatusCode().value());
        return ResponseEntity.status(status).headers(error.getHeaders())
            .body(problem(status, status.getReasonPhrase(), error.getBody().getDetail()));
    }

    private ProblemDetail problem(HttpStatus status, String title, String message) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, message);
        detail.setType(URI.create("https://reverde.tn/problems/" + status.value())); detail.setTitle(title);
        detail.setProperty("timestamp", Instant.now()); return detail;
    }
}
