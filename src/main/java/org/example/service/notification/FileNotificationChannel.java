package org.example.service.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

/**
 * Writes OTP codes to a file in the project root ({@code otp-codes.txt}).
 * Always available, and also used as the fallback sink for other channels.
 */
public class FileNotificationChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(FileNotificationChannel.class);
    private static final Path OUTPUT = Path.of("otp-codes.txt");

    @Override
    public Channel channel() {
        return Channel.FILE;
    }

    @Override
    public void send(String recipient, String code, String operationId) {
        String line = "%s | operation=%s | recipient=%s | code=%s%n".formatted(
                Instant.now(), operationId, recipient, code);
        try {
            Files.writeString(OUTPUT, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            log.info("OTP code written to file {}", OUTPUT.toAbsolutePath());
        } catch (IOException e) {
            throw new RuntimeException("Failed to write OTP code to file", e);
        }
    }
}
