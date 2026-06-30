package org.example.http.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import org.example.http.BaseHandler;
import org.example.http.HttpUtils;
import org.example.http.Json;
import org.example.http.SecurityContext;
import org.example.service.ApiException;
import org.example.service.JwtService.AuthPrincipal;
import org.example.service.OtpService;
import org.example.service.notification.Channel;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * User-facing OTP API under {@code /api/otp}:
 * <ul>
 *     <li>POST {@code /api/otp/generate} — generate a code and deliver it</li>
 *     <li>POST {@code /api/otp/validate} — validate a received code</li>
 * </ul>
 * Both require a valid token (any authenticated user).
 */
public class OtpHandler extends BaseHandler {

    private final OtpService otpService;
    private final SecurityContext security;

    public OtpHandler(OtpService otpService, SecurityContext security) {
        this.otpService = otpService;
        this.security = security;
    }

    @Override
    protected void route(HttpExchange exchange) throws IOException {
        AuthPrincipal principal = security.authenticate(exchange);
        String path = exchange.getRequestURI().getPath();
        switch (path) {
            case "/api/otp/generate" -> generate(exchange, principal);
            case "/api/otp/validate" -> validate(exchange, principal);
            default -> HttpUtils.sendError(exchange, 404, "Not found");
        }
    }

    private void generate(HttpExchange exchange, AuthPrincipal principal) throws IOException {
        requireMethod(exchange, "POST");
        JsonNode body = Json.parse(HttpUtils.readBody(exchange));

        String operationId = optText(body, "operationId");
        String recipient = optText(body, "recipient");
        Channel channel = parseChannel(body.path("channel").asText("FILE"));

        OtpService.GenerationResult result =
                otpService.generate(principal.userId(), operationId, channel, recipient);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("codeId", result.codeId());
        response.put("operationId", result.operationId());
        response.put("expiresAt", result.expiresAt().toString());
        response.put("requestedChannel", result.delivery().requested().name());
        response.put("deliveredVia", result.delivery().deliveredVia().name());
        response.put("fellBackToFile", result.delivery().fellBack());
        if (result.delivery().error() != null) {
            response.put("deliveryError", result.delivery().error());
        }
        HttpUtils.sendJson(exchange, 201, response);
    }

    private void validate(HttpExchange exchange, AuthPrincipal principal) throws IOException {
        requireMethod(exchange, "POST");
        JsonNode body = Json.parse(HttpUtils.readBody(exchange));

        String operationId = optText(body, "operationId");
        String code = optText(body, "code");

        otpService.validate(principal.userId(), operationId, code);
        HttpUtils.sendJson(exchange, 200, Map.of("status", "VALID"));
    }

    private static String optText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return text.isBlank() ? null : text;
    }

    private static Channel parseChannel(String raw) {
        try {
            return Channel.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("channel must be one of SMS, EMAIL, TELEGRAM, FILE");
        }
    }
}
