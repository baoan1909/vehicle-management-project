package com.ban.vehicle_management.shared.advice;

import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.AccountDeletionBlockedException;
import com.ban.vehicle_management.shared.exception.OrganizationClosureConfirmationRequiredException;
import com.ban.vehicle_management.shared.exception.CaptchaValidationException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.CustomerIdentityRequiredException;
import com.ban.vehicle_management.shared.exception.FeatureDisabledException;
import com.ban.vehicle_management.shared.exception.KnowledgeFileValidationException;
import com.ban.vehicle_management.shared.exception.MapRequestLimitException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.exception.PublicSupportRateLimitException;
import com.ban.vehicle_management.shared.exception.ServiceUnavailableException;
import com.ban.vehicle_management.shared.exception.TooManyRequestsException;
import com.ban.vehicle_management.shared.exception.UserGuideException;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.Map;
import java.time.Duration;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.access.AccessDeniedException;
import com.ban.vehicle_management.shared.exception.ScopedAccessDeniedException;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@ControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleNotFoundException(
            NotFoundException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(HttpStatus.NOT_FOUND, exception.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleBadRequestException(
            BadRequestException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, exception.getMessage(), request.getRequestURI(), exception.code(), exception.field());
    }

    @ExceptionHandler(CaptchaValidationException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleCaptchaValidationException(
            CaptchaValidationException exception,
            HttpServletRequest request
    ) {
        ApiResponse<Map<String, Object>> response = ApiResponse.fail(
                exception.getMessage(),
                Map.of(
                        "status", HttpStatus.BAD_REQUEST.value(),
                        "error", HttpStatus.BAD_REQUEST.getReasonPhrase(),
                        "path", request.getRequestURI(),
                        "code", exception.code()
                )
        );
        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(KnowledgeFileValidationException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleKnowledgeFileValidationException(
            KnowledgeFileValidationException exception,
            HttpServletRequest request
    ) {
        ApiResponse<Map<String, Object>> response = ApiResponse.fail(
                exception.getMessage(),
                Map.of(
                        "status", HttpStatus.BAD_REQUEST.value(),
                        "error", HttpStatus.BAD_REQUEST.getReasonPhrase(),
                        "path", request.getRequestURI(),
                        "code", exception.code()
                )
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleConflictException(
            ConflictException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(HttpStatus.CONFLICT, exception.getMessage(), request.getRequestURI(), exception.code(), exception.field());
    }

    @ExceptionHandler(AccountDeletionBlockedException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleAccountDeletionBlockedException(
            AccountDeletionBlockedException exception,
            HttpServletRequest request
    ) {
        ApiResponse<Map<String, Object>> response = ApiResponse.fail(
                exception.getMessage(),
                Map.of(
                        "status", HttpStatus.CONFLICT.value(),
                        "error", HttpStatus.CONFLICT.getReasonPhrase(),
                        "path", request.getRequestURI(),
                        "code", "ACCOUNT_DELETION_BLOCKED",
                        "blockers", exception.blockers()
                )
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(OrganizationClosureConfirmationRequiredException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleOrganizationClosureConfirmationRequiredException(
            OrganizationClosureConfirmationRequiredException exception,
            HttpServletRequest request
    ) {
        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("status", HttpStatus.CONFLICT.value());
        data.put("error", HttpStatus.CONFLICT.getReasonPhrase());
        data.put("path", request.getRequestURI());
        data.put("code", "ORGANIZATION_CLOSURE_CONFIRMATION_REQUIRED");
        data.put("impact", exception.impact());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.fail(exception.getMessage(), data));
    }

    @ExceptionHandler(CustomerIdentityRequiredException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleCustomerIdentityRequiredException(
            CustomerIdentityRequiredException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(UserGuideException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleUserGuideException(
            UserGuideException exception,
            HttpServletRequest request
    ) {
        HttpStatus status = exception.getErrorCode().httpStatus();
        ApiResponse<Map<String, Object>> response = ApiResponse.fail(
                exception.getMessage(),
                Map.of(
                        "status", status.value(),
                        "error", status.getReasonPhrase(),
                        "path", request.getRequestURI(),
                        "code", exception.getErrorCode().name()
                )
        );
        return ResponseEntity.status(status).body(response);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleOptimisticLockingFailureException(
            OptimisticLockingFailureException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(
                HttpStatus.CONFLICT,
                "Draft layout was changed by another editor; reload before saving again",
                request.getRequestURI()
        );
    }
    @ExceptionHandler(FeatureDisabledException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleFeatureDisabledException(
            FeatureDisabledException exception,
            HttpServletRequest request
    ) {
        ApiResponse<Map<String, Object>> response = ApiResponse.fail(
                exception.getMessage(),
                Map.of(
                        "status", HttpStatus.SERVICE_UNAVAILABLE.value(),
                        "error", HttpStatus.SERVICE_UNAVAILABLE.getReasonPhrase(),
                        "path", request.getRequestURI(),
                        "code", "FEATURE_DISABLED",
                        "feature", exception.feature()
                )
        );
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }
    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleServiceUnavailableException(
            ServiceUnavailableException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleTooManyRequestsException(
            TooManyRequestsException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(HttpStatus.TOO_MANY_REQUESTS, exception.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(PublicSupportRateLimitException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handlePublicSupportRateLimitException(
            PublicSupportRateLimitException exception,
            HttpServletRequest request
    ) {
        ApiResponse<Map<String, Object>> response = ApiResponse.fail(
                exception.getMessage(),
                Map.of(
                        "status", HttpStatus.TOO_MANY_REQUESTS.value(),
                        "error", HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                        "path", request.getRequestURI(),
                        "code", exception.code(),
                        "retryAfterSeconds", exception.retryAfterSeconds()
                )
        );
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(exception.retryAfterSeconds()))
                .body(response);
    }

    @ExceptionHandler(MapRequestLimitException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleMapRequestLimitException(
            MapRequestLimitException exception,
            HttpServletRequest request
    ) {
        OffsetDateTime now = OffsetDateTime.now(exception.retryAfter().getOffset());
        long retryAfterSeconds = Math.max(1L, Duration.between(now, exception.retryAfter()).toSeconds());
        ApiResponse<Map<String, Object>> response = ApiResponse.fail(
                exception.getMessage(),
                Map.of(
                        "status", HttpStatus.TOO_MANY_REQUESTS.value(),
                        "error", HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                        "path", request.getRequestURI(),
                        "code", exception.code(),
                        "retryAfter", exception.retryAfter().toString()
                )
        );
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(retryAfterSeconds))
                .body(response);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleIllegalArgumentException(
            IllegalArgumentException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, exception.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler({
            BindException.class,
            HandlerMethodValidationException.class,
            ConstraintViolationException.class,
            MissingServletRequestParameterException.class,
            MissingRequestHeaderException.class,
            MissingServletRequestPartException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleValidationException(
            Exception exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Dữ liệu gửi lên không hợp lệ", request.getRequestURI());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleMalformedRequestBody(
            HttpMessageNotReadableException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Nội dung yêu cầu không đúng định dạng", request.getRequestURI());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleMethodNotSupportedException(
            HttpRequestMethodNotSupportedException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(
                HttpStatus.METHOD_NOT_ALLOWED,
                "Phương thức HTTP không được hỗ trợ cho đường dẫn này",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleMediaTypeNotSupportedException(
            HttpMediaTypeNotSupportedException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Định dạng dữ liệu gửi lên không được hỗ trợ",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleAuthenticationCredentialsNotFoundException(
            AuthenticationCredentialsNotFoundException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(
                HttpStatus.UNAUTHORIZED,
                "Bạn cần đăng nhập để thực hiện thao tác này",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleAuthenticationException(
            AuthenticationException exception,
            HttpServletRequest request
    ) {
        return buildErrorResponse(
                HttpStatus.UNAUTHORIZED,
                "Phiên đăng nhập không hợp lệ hoặc đã hết hạn",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(ScopedAccessDeniedException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleScopedAccessDeniedException(
            ScopedAccessDeniedException exception,
            HttpServletRequest request
    ) {
        LOGGER.warn("Scoped access denied at {} [{}]: {}", request.getRequestURI(), exception.code(), exception.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.fail(
                exception.getMessage(),
                Map.of(
                        "status", HttpStatus.FORBIDDEN.value(),
                        "error", HttpStatus.FORBIDDEN.getReasonPhrase(),
                        "code", exception.code(),
                        "path", request.getRequestURI()
                )
        ));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleAccessDeniedException(
            AccessDeniedException exception,
            HttpServletRequest request
    ) {
        LOGGER.warn("Access denied at {}: {}", request.getRequestURI(), exception.getMessage());
        return buildErrorResponse(
                HttpStatus.FORBIDDEN,
                "Bạn không có quyền thực hiện thao tác này",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(RequestRejectedException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleRequestRejectedException(
            RequestRejectedException exception,
            HttpServletRequest request
    ) {
        LOGGER.warn("Rejected request at {}: {}", request.getRequestURI(), exception.getMessage());
        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                buildRequestRejectedMessage(exception),
                request.getRequestURI()
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleUnexpectedException(
            Exception exception,
            HttpServletRequest request
    ) {
        LOGGER.error("Unhandled exception at {}: {}", request.getRequestURI(), exception.getMessage(), exception);
        return buildErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Hệ thống đang gặp sự cố. Vui lòng thử lại sau",
                request.getRequestURI()
        );
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> buildErrorResponse(
            HttpStatus httpStatus,
            String message,
            String path
    ) {
        return buildErrorResponse(httpStatus, message, path, null, null);
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> buildErrorResponse(
            HttpStatus httpStatus,
            String message,
            String path,
            String code,
            String field
    ) {
        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("status", httpStatus.value());
        data.put("error", httpStatus.getReasonPhrase());
        data.put("path", path);
        if (code != null) data.put("code", code);
        if (field != null) data.put("field", field);
        ApiResponse<Map<String, Object>> response = ApiResponse.fail(
                message,
                data
        );
        return ResponseEntity.status(httpStatus).body(response);
    }

    private String buildRequestRejectedMessage(RequestRejectedException exception) {
        String message = exception.getMessage();
        if (message != null && message.contains("parameter name")) {
            return "Yêu cầu bị từ chối do tham số không đúng định dạng. Vui lòng gửi dữ liệu JSON trong nội dung yêu cầu";
        }
        return "Yêu cầu bị từ chối bởi chính sách bảo mật";
    }
}


