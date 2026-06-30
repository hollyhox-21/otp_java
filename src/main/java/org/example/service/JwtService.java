package org.example.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.example.config.AppConfig;
import org.example.model.Role;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Issues and verifies HMAC-SHA256 JWTs (Auth0 java-jwt), following the approach
 * in the referenced Okta tutorial. The token's subject is the user id and a
 * custom {@code role} claim carries the authority.
 */
public class JwtService {

    private final Algorithm algorithm;
    private final JWTVerifier verifier;
    private final String issuer;
    private final long ttlMinutes;

    public JwtService(AppConfig config) {
        String secret = config.get("jwt.secret");
        this.issuer = config.get("jwt.issuer", "otp-service");
        this.ttlMinutes = config.getInt("jwt.ttlMinutes", 60);
        this.algorithm = Algorithm.HMAC256(secret);
        this.verifier = JWT.require(algorithm).withIssuer(issuer).build();
    }

    public String issue(long userId, String login, Role role) {
        Instant now = Instant.now();
        return JWT.create()
                .withIssuer(issuer)
                .withSubject(Long.toString(userId))
                .withClaim("login", login)
                .withClaim("role", role.name())
                .withIssuedAt(now)
                .withExpiresAt(now.plus(ttlMinutes, ChronoUnit.MINUTES))
                .sign(algorithm);
    }

    /** Verifies the token signature/expiry and returns the principal, or throws 401. */
    public AuthPrincipal verify(String token) {
        try {
            DecodedJWT jwt = verifier.verify(token);
            long userId = Long.parseLong(jwt.getSubject());
            Role role = Role.valueOf(jwt.getClaim("role").asString());
            String login = jwt.getClaim("login").asString();
            return new AuthPrincipal(userId, login, role);
        } catch (JWTVerificationException | IllegalArgumentException e) {
            throw ApiException.unauthorized("Invalid or expired token");
        }
    }

    /** The authenticated caller, extracted from a verified JWT. */
    public record AuthPrincipal(long userId, String login, Role role) {
    }
}
