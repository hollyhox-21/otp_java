package org.example.http;

import com.sun.net.httpserver.HttpExchange;
import org.example.model.Role;
import org.example.service.ApiException;
import org.example.service.JwtService;
import org.example.service.JwtService.AuthPrincipal;

/** Extracts and authorizes the caller from the {@code Authorization: Bearer} header. */
public class SecurityContext {

    private final JwtService jwtService;

    public SecurityContext(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    /** Verifies the bearer token and returns the principal, or throws 401. */
    public AuthPrincipal authenticate(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw ApiException.unauthorized("Missing bearer token");
        }
        String token = header.substring("Bearer ".length()).trim();
        AuthPrincipal principal = jwtService.verify(token);
        // Expose the caller to the access log (see BaseHandler).
        RequestContext.setPrincipal(principal.login() + "/" + principal.role());
        return principal;
    }

    /** Authenticates and requires the caller to hold the given role, else 403. */
    public AuthPrincipal requireRole(HttpExchange exchange, Role role) {
        AuthPrincipal principal = authenticate(exchange);
        if (principal.role() != role) {
            throw ApiException.forbidden("Requires role " + role);
        }
        return principal;
    }
}
