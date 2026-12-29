package dev.stocktokendesk.api;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
final class ApiRequestLog extends OncePerRequestFilter {
    static final String HEADER = "X-Request-Id";
    static final String ID = ApiRequestLog.class.getName() + ".id";
    static final String FAILURE = ApiRequestLog.class.getName() + ".failure";
    private static final Logger LOG = LoggerFactory.getLogger(ApiRequestLog.class);

    record Failure(String code, String diagnostic) {}

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(request.getContextPath() + "/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String id = UUID.randomUUID().toString();
        request.setAttribute(ID, id);
        response.setHeader(HEADER, id);
        long start = System.nanoTime();
        try (MDC.MDCCloseable ignored = MDC.putCloseable(RequestContextFields.REQUEST_ID, id)) {
            boolean completed = false;
            try {
                chain.doFilter(request, response);
                completed = true;
            } finally {
                int status = completed ? response.getStatus() : HttpStatus.INTERNAL_SERVER_ERROR.value();
                Failure failure = (Failure) request.getAttribute(FAILURE);
                Level level = HttpStatusCode.valueOf(status).isError() ? Level.ERROR : Level.INFO;
                LOG.atLevel(level).log("requestId={} method={} path={} params={} status={} code={} diagnostic={} elapsedMs={}",
                        id, RequestFields.method(request), RequestFields.path(request), RequestFields.parameters(request), status,
                        failure == null ? "-" : failure.code(), failure == null ? "-" : failure.diagnostic(),
                        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
            }
        }
    }
}
