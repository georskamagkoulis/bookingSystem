package gr.skam.booking.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Writes the security layer's 401 and 403 answers as problem details, like every other
 * error of the API.
 *
 * <p>These errors happen in a servlet filter, before any controller runs, so the
 * {@code @RestControllerAdvice} never sees them. The body never says why a token failed
 * (expired, bad signature, revoked): that detail would only help an attacker.
 */
final class ProblemResponses implements AuthenticationEntryPoint, AccessDeniedHandler {

    // Fixed bodies, never built from request data, so nothing can be injected into them.
    private static final String UNAUTHORIZED_BODY = """
            {"type":"about:blank","title":"Unauthorized","status":401,\
            "detail":"Log in to use this endpoint"}""";
    private static final String FORBIDDEN_BODY = """
            {"type":"about:blank","title":"Forbidden","status":403,\
            "detail":"This account may not use this endpoint"}""";

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        write(response, HttpStatus.UNAUTHORIZED, UNAUTHORIZED_BODY);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws IOException {
        write(response, HttpStatus.FORBIDDEN, FORBIDDEN_BODY);
    }

    private static void write(HttpServletResponse response, HttpStatus status, String body)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(body);
    }
}
