package team.ft.reponote.common;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {
    @ExceptionHandler(team.ft.reponote.common.error.Problem.class)
    public ResponseEntity<ApiError> problem(team.ft.reponote.common.error.Problem error) {
        return ResponseEntity.status(error.status)
                .body(new ApiError(error.code, error.getMessage(), Map.of()));
    }
    public record ApiError(String code, String message, Map<String, String> fieldErrors) {}

    @ExceptionHandler(ProjectNotFoundException.class)
    public ResponseEntity<ApiError> notFound(ProjectNotFoundException error) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError("PROJECT_NOT_FOUND", error.getMessage(), Map.of()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException error) {
        Map<String, String> fields = new LinkedHashMap<>();
        error.getBindingResult().getFieldErrors()
                .forEach(field -> fields.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return ResponseEntity.badRequest()
                .body(new ApiError("VALIDATION_ERROR", "입력값을 확인하세요.", fields));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> badRequest(Exception error) {
        return ResponseEntity.badRequest()
                .body(new ApiError("INVALID_REQUEST", "JSON 본문 또는 경로 값 형식을 확인하세요.", Map.of()));
    }
}
