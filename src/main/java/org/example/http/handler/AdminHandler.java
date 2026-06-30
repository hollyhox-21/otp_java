package org.example.http.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import org.example.http.BaseHandler;
import org.example.http.HttpUtils;
import org.example.http.Json;
import org.example.http.SecurityContext;
import org.example.model.OtpConfig;
import org.example.model.Role;
import org.example.model.User;
import org.example.service.AdminService;
import org.example.service.ApiException;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Admin-only API under {@code /api/admin}:
 * <ul>
 *     <li>GET/PUT {@code /api/admin/otp-config}</li>
 *     <li>GET {@code /api/admin/users}</li>
 *     <li>DELETE {@code /api/admin/users/{id}}</li>
 * </ul>
 * Every route requires a valid ADMIN token.
 */
public class AdminHandler extends BaseHandler {

    private final AdminService adminService;
    private final SecurityContext security;

    public AdminHandler(AdminService adminService, SecurityContext security) {
        this.adminService = adminService;
        this.security = security;
    }

    @Override
    protected void route(HttpExchange exchange) throws IOException {
        // Authorize first: any non-admin (or anonymous) caller is rejected here.
        security.requireRole(exchange, Role.ADMIN);

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod().toUpperCase();

        if (path.equals("/api/admin/otp-config")) {
            switch (method) {
                case "GET" -> getConfig(exchange);
                case "PUT" -> updateConfig(exchange);
                default -> throw new ApiException(405, "Method not allowed");
            }
        } else if (path.equals("/api/admin/users")) {
            requireMethod(exchange, "GET");
            listUsers(exchange);
        } else if (path.startsWith("/api/admin/users/")) {
            requireMethod(exchange, "DELETE");
            deleteUser(exchange, path);
        } else {
            HttpUtils.sendError(exchange, 404, "Not found");
        }
    }

    private void getConfig(HttpExchange exchange) throws IOException {
        OtpConfig config = adminService.getConfig();
        HttpUtils.sendJson(exchange, 200, configBody(config));
    }

    private void updateConfig(HttpExchange exchange) throws IOException {
        JsonNode body = Json.parse(HttpUtils.readBody(exchange));
        if (!body.has("codeLength") || !body.has("ttlSeconds")) {
            throw ApiException.badRequest("codeLength and ttlSeconds are required");
        }
        OtpConfig updated = adminService.updateConfig(
                body.get("codeLength").asInt(), body.get("ttlSeconds").asInt());
        HttpUtils.sendJson(exchange, 200, configBody(updated));
    }

    private void listUsers(HttpExchange exchange) throws IOException {
        List<Map<String, Object>> users = adminService.listNonAdminUsers().stream()
                .map(this::userBody)
                .toList();
        HttpUtils.sendJson(exchange, 200, users);
    }

    private void deleteUser(HttpExchange exchange, String path) throws IOException {
        String idPart = path.substring("/api/admin/users/".length());
        long userId;
        try {
            userId = Long.parseLong(idPart);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid user id");
        }
        adminService.deleteUser(userId);
        HttpUtils.sendEmpty(exchange, 204);
    }

    private Map<String, Object> configBody(OtpConfig config) {
        return Map.of(
                "codeLength", config.getCodeLength(),
                "ttlSeconds", config.getTtlSeconds()
        );
    }

    private Map<String, Object> userBody(User user) {
        return Map.of(
                "id", user.getId(),
                "login", user.getLogin(),
                "role", user.getRole().name(),
                "createdAt", user.getCreatedAt().toString()
        );
    }
}
