package org.example.http.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import org.example.http.BaseHandler;
import org.example.http.HttpUtils;
import org.example.http.Json;
import org.example.model.Role;
import org.example.model.User;
import org.example.service.ApiException;
import org.example.service.AuthService;

import java.io.IOException;
import java.util.Map;

/**
 * Handles {@code /api/auth/register} and {@code /api/auth/login}.
 * These endpoints are public (no token required).
 */
public class AuthHandler extends BaseHandler {

    private final AuthService authService;

    public AuthHandler(AuthService authService) {
        this.authService = authService;
    }

    @Override
    protected void route(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        switch (path) {
            case "/api/auth/register" -> register(exchange);
            case "/api/auth/login" -> login(exchange);
            default -> HttpUtils.sendError(exchange, 404, "Not found");
        }
    }

    private void register(HttpExchange exchange) throws IOException {
        requireMethod(exchange, "POST");
        JsonNode body = Json.parse(HttpUtils.readBody(exchange));

        String login = text(body, "login");
        String password = text(body, "password");
        Role role = parseRole(body.path("role").asText("USER"));

        User user = authService.register(login, password, role);
        HttpUtils.sendJson(exchange, 201, Map.of(
                "id", user.getId(),
                "login", user.getLogin(),
                "role", user.getRole().name()
        ));
    }

    private void login(HttpExchange exchange) throws IOException {
        requireMethod(exchange, "POST");
        JsonNode body = Json.parse(HttpUtils.readBody(exchange));

        String login = text(body, "login");
        String password = text(body, "password");

        String token = authService.login(login, password);
        HttpUtils.sendJson(exchange, 200, Map.of("token", token));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static Role parseRole(String raw) {
        try {
            return Role.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("role must be ADMIN or USER");
        }
    }
}
