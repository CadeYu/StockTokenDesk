package dev.stocktokendesk.api;

import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
final class ApiErrors extends ResponseEntityExceptionHandler {
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest context) {
        ServletWebRequest servlet = (ServletWebRequest) context;
        if (servlet.getResponse() != null && servlet.getResponse().isCommitted()) return null;
        if (ex instanceof ApiFailure failure) {
            ResponseEntity<Object> response = problem(servlet.getRequest(), status, headers, failure.code(),
                    failure.getReason(), failure.diagnostic());
            if (ApiErrorCode.INSUFFICIENT_LIQUIDITY.value().equals(failure.code()) && response.getBody() instanceof ProblemDetail detail) {
                detail.setProperty("reason", failure.code());
            }
            return response;
        }
        HttpStatus known = HttpStatus.resolve(status.value());
        String code = known == null ? ApiErrorCode.HTTP_ERROR.value() : known.name();
        String detail = known == null ? "Request failed" : known.getReasonPhrase();
        if (ex.getClass() == ResponseStatusException.class && ((ResponseStatusException) ex).getReason() != null) {
            detail = ((ResponseStatusException) ex).getReason();
        }
        return problem(servlet.getRequest(), status, headers, code, detail, ex.getClass().getSimpleName());
    }

    @ExceptionHandler({SQLException.class, DataAccessException.class, org.apache.ibatis.exceptions.PersistenceException.class})
    ResponseEntity<Object> database(Exception ex, HttpServletRequest request) {
        return problem(request, HttpStatus.SERVICE_UNAVAILABLE, HttpHeaders.EMPTY, ApiErrorCode.DATABASE_UNAVAILABLE.value(),
                "Data source unavailable", location(ex));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> unexpected(Exception ex, HttpServletRequest request) {
        return problem(request, HttpStatus.INTERNAL_SERVER_ERROR, HttpHeaders.EMPTY, ApiErrorCode.INTERNAL_ERROR.value(),
                "Unexpected server error", location(ex));
    }

    private static String location(Exception ex) {
        // Keep the failing frames without exposing JDBC URLs, bind values or exception messages.
        StringBuilder diagnostic = new StringBuilder(ex.getClass().getSimpleName());
        Throwable cause = ex;
        for (int depth = 0; cause != null && depth < 6; depth++, cause = cause.getCause()) {
            if (cause instanceof SQLException sql) {
                String state = sql.getSQLState();
                diagnostic.append(".sqlState=").append(state != null && state.matches("[A-Z0-9]{5}") ? state : "unknown")
                        .append(".vendorCode=").append(sql.getErrorCode());
                break;
            }
        }
        StringBuilder frames = new StringBuilder();
        int appended = 0;
        for (StackTraceElement frame : ex.getStackTrace()) {
            if (!frame.getClassName().startsWith("dev.stocktokendesk.")) {
                continue;
            }
            if (appended > 0) {
                frames.append(" <- ");
            }
            frames.append(frame);
            appended++;
            if (appended == 6) {
                break;
            }
        }
        return diagnostic + "@" + frames;
    }

    private static ResponseEntity<Object> problem(HttpServletRequest request, HttpStatusCode status, HttpHeaders headers,
            String code, String detail, String diagnostic) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        Object id = request.getAttribute(ApiRequestLog.ID);
        if (id != null) body.setInstance(java.net.URI.create("urn:uuid:" + id));
        body.setProperty("code", code);
        body.setProperty("requestId", id);
        request.setAttribute(ApiRequestLog.FAILURE, new ApiRequestLog.Failure(code, diagnostic));
        return ResponseEntity.status(status).headers(headers).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .cacheControl(org.springframework.http.CacheControl.noStore()).body(body);
    }
}
