package org.example.service.notification;

/** A single delivery mechanism for an OTP code. */
public interface NotificationChannel {

    /** Which channel this implementation serves. */
    Channel channel();

    /**
     * Delivers the code to the recipient.
     *
     * @param recipient   phone number, email, Telegram chat id, etc. (channel-specific)
     * @param code        the OTP code
     * @param operationId operation the code protects (may be null)
     * @throws RuntimeException if delivery fails (caller decides on fallback)
     */
    void send(String recipient, String code, String operationId);
}
