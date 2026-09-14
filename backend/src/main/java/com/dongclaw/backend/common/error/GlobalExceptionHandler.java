package com.dongclaw.backend.common.error;

import com.dongclaw.backend.common.api.ApiFieldError;
import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.io.IOException;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String REQUIRED = "REQUIRED";
    private static final String INVALID = "INVALID";
    private static final String INVALID_FORMAT = "INVALID_FORMAT";
    private static final String VALIDATION_MESSAGE = "请求参数不符合要求";

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException exception) {
        log.warn("业务请求被拒绝 requestId={} code={}", RequestContext.requestId(), exception.code());
        return ResponseEntity
                .status(exception.httpStatus())
                .body(ApiResponse.failure(exception.code(), exception.getMessage(), List.of()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception) {
        final List<ApiFieldError> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(this::toFieldError)
                .toList();
        return validationResponse(errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException exception) {
        final List<ApiFieldError> errors = exception.getConstraintViolations().stream()
                .map(this::toFieldError)
                .toList();
        return validationResponse(errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleMessageNotReadable(HttpMessageNotReadableException exception) {
        return validationResponse(List.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        final ApiFieldError error = new ApiFieldError(
                exception.getName(),
                INVALID_FORMAT,
                "参数格式不正确");
        return validationResponse(List.of(error));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingRequestHeader(MissingRequestHeaderException exception) {
        final ApiFieldError error = new ApiFieldError(
                exception.getHeaderName(),
                REQUIRED,
                "请求头不能为空");
        return validationResponse(List.of(error));
    }

    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class,
            MultipartException.class})
    public ResponseEntity<ApiResponse<Void>> handleMissingRequestContent(Exception exception) {
        return validationResponse(List.of());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException exception) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(ApiResponse.failure(
                BusinessCode.COMMON_VALIDATION_FAILED,
                "请求内容类型不受支持",
                List.of()));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException exception) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(ApiResponse.failure(
                BusinessCode.COMMON_VALIDATION_FAILED,
                "请求方法不受支持",
                List.of()));
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ApiResponse<Void>> handleMediaTypeNotAcceptable(
            HttpMediaTypeNotAcceptableException exception) {
        return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).body(ApiResponse.failure(
                BusinessCode.COMMON_VALIDATION_FAILED,
                "无法生成客户端可接受的响应类型",
                List.of()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResourceFound(NoResourceFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.failure(
                BusinessCode.COMMON_RESOURCE_NOT_FOUND,
                "请求的资源不存在",
                List.of()));
    }

    /** SSE 客户端切换会话或退出时会主动断开，响应已不可写，不能再序列化 JSON。 */
    @ExceptionHandler(IOException.class)
    public void handleDisconnectedClient(IOException exception) {
        log.debug("客户端已断开流式连接 requestId={} message={}",
                RequestContext.requestId(), exception.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(Exception exception) {
        final String requestId = RequestContext.requestId();
        log.error("未预期服务端错误 requestId={}", requestId, exception);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.failure(
                        BusinessCode.SYSTEM_INTERNAL_ERROR,
                        "服务暂时不可用，请稍后重试",
                        List.of()));
    }

    private ResponseEntity<ApiResponse<Void>> validationResponse(List<ApiFieldError> errors) {
        return ResponseEntity
                .badRequest()
                .body(ApiResponse.failure(
                        BusinessCode.COMMON_VALIDATION_FAILED,
                        VALIDATION_MESSAGE,
                        errors));
    }

    private ApiFieldError toFieldError(FieldError error) {
        return new ApiFieldError(
                error.getField(),
                validationCode(error.getCode()),
                error.getDefaultMessage() == null ? VALIDATION_MESSAGE : error.getDefaultMessage());
    }

    private ApiFieldError toFieldError(ConstraintViolation<?> violation) {
        final String annotation = violation.getConstraintDescriptor()
                .getAnnotation()
                .annotationType()
                .getSimpleName();
        return new ApiFieldError(
                fieldName(violation.getPropertyPath()),
                validationCode(annotation),
                violation.getMessage());
    }

    private String validationCode(String validationType) {
        if ("NotNull".equals(validationType)
                || "NotBlank".equals(validationType)
                || "NotEmpty".equals(validationType)) {
            return REQUIRED;
        }
        return INVALID;
    }

    private String fieldName(Path propertyPath) {
        String fieldName = propertyPath.toString();
        for (Path.Node node : propertyPath) {
            if (node.getName() != null) {
                fieldName = node.getName();
            }
        }
        return fieldName;
    }
}
