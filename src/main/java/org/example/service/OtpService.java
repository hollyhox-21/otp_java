package org.example.service;

import org.example.dao.OtpCodeDao;
import org.example.dao.OtpConfigDao;
import org.example.model.OtpCode;
import org.example.model.OtpConfig;
import org.example.service.notification.Channel;
import org.example.service.notification.NotificationDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Generation, delivery and validation of OTP codes (user-facing business logic). */
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpCodeDao otpCodeDao;
    private final OtpConfigDao otpConfigDao;
    private final NotificationDispatcher dispatcher;

    public OtpService(OtpCodeDao otpCodeDao, OtpConfigDao otpConfigDao,
                      NotificationDispatcher dispatcher) {
        this.otpCodeDao = otpCodeDao;
        this.otpConfigDao = otpConfigDao;
        this.dispatcher = dispatcher;
    }

    /**
     * Generates a code (length/TTL from the singleton config), persists it as
     * ACTIVE, and delivers it over the requested channel.
     */
    public GenerationResult generate(long userId, String operationId, Channel channel, String recipient) {
        if (channel != Channel.FILE && (recipient == null || recipient.isBlank())) {
            throw ApiException.badRequest("recipient is required for channel " + channel);
        }

        OtpConfig config = otpConfigDao.get();
        String code = randomCode(config.getCodeLength());
        Instant now = Instant.now();
        Instant expiresAt = now.plus(config.getTtlSeconds(), ChronoUnit.SECONDS);

        OtpCode saved = otpCodeDao.insert(userId, operationId, code, now, expiresAt);
        log.info("Generated OTP code id={} for user={} operation={} via {}",
                saved.getId(), userId, operationId, channel);

        NotificationDispatcher.DeliveryResult delivery =
                dispatcher.dispatch(channel, recipient, code, operationId);

        return new GenerationResult(saved.getId(), operationId, expiresAt, delivery);
    }

    /**
     * Validates a code for a user. Marks it USED on success. A code whose TTL has
     * elapsed (even if the expiry scheduler has not run yet) is treated as expired.
     */
    public void validate(long userId, String operationId, String code) {
        if (code == null || code.isBlank()) {
            throw ApiException.badRequest("code is required");
        }

        OtpCode otp = otpCodeDao.findActiveForValidation(userId, operationId, code)
                .orElseThrow(() -> ApiException.badRequest("Invalid code"));

        if (!otp.getExpiresAt().isAfter(Instant.now())) {
            // Lazily reflect expiry; the scheduler will also catch it.
            otpCodeDao.expireOverdue(Instant.now());
            throw ApiException.badRequest("Code has expired");
        }

        int updated = otpCodeDao.markUsed(otp.getId(), Instant.now());
        if (updated == 0) {
            // Lost a race — another request consumed/expired it first.
            throw ApiException.badRequest("Invalid code");
        }
        log.info("OTP code id={} validated for user={}", otp.getId(), userId);
    }

    private static String randomCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }

    /** Result of a successful generation (the code itself is delivered, not returned). */
    public record GenerationResult(long codeId, String operationId, Instant expiresAt,
                                   NotificationDispatcher.DeliveryResult delivery) {
    }
}
