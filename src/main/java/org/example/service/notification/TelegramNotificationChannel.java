package org.example.service.notification;

import org.example.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Sends OTP codes via the Telegram Bot API ({@code sendMessage}). The recipient
 * is a Telegram chat id.
 *
 * <p>The channel stays disabled until a bot token is set in
 * {@code telegram.properties}; while disabled {@link #isEnabled()} is false and
 * the dispatcher falls back to the file sink. (Wiring a real bot is the
 * "add later" step.)
 */
public class TelegramNotificationChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(TelegramNotificationChannel.class);

    private final String botToken;
    private final String apiBaseUrl;
    private final HttpClient httpClient;

    public TelegramNotificationChannel() {
        var config = AppConfig.readClasspath("telegram.properties");
        this.botToken = config.getProperty("telegram.botToken", "").trim();
        this.apiBaseUrl = config.getProperty("telegram.apiBaseUrl", "https://api.telegram.org").trim();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public boolean isEnabled() {
        return !botToken.isBlank();
    }

    @Override
    public Channel channel() {
        return Channel.TELEGRAM;
    }

    @Override
    public void send(String chatId, String code, String operationId) {
        if (!isEnabled()) {
            throw new IllegalStateException("Telegram channel is not configured (missing bot token)");
        }
        try {
            String text = "Your verification code is: " + code
                    + (operationId != null ? "\nOperation: " + operationId : "");
            String url = "%s/bot%s/sendMessage?chat_id=%s&text=%s".formatted(
                    apiBaseUrl,
                    botToken,
                    URLEncoder.encode(chatId, StandardCharsets.UTF_8),
                    URLEncoder.encode(text, StandardCharsets.UTF_8));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new RuntimeException("Telegram API returned " + response.statusCode()
                        + ": " + response.body());
            }
            log.info("OTP code sent via Telegram to chat {}", chatId);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to send Telegram message to " + chatId, e);
        }
    }
}
