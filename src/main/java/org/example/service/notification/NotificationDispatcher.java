package org.example.service.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.Map;

/**
 * Routes an OTP code to the requested {@link Channel}. If the primary channel
 * fails (emulator down, Telegram not configured, etc.) the code is always
 * written to the file sink so it is never lost, and the failure is logged.
 */
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private final Map<Channel, NotificationChannel> channels = new EnumMap<>(Channel.class);
    private final FileNotificationChannel fileChannel;

    public NotificationDispatcher() {
        this.fileChannel = new FileNotificationChannel();
        register(fileChannel);
        register(new EmailNotificationChannel());
        register(new SmsNotificationChannel());
        register(new TelegramNotificationChannel());
    }

    private void register(NotificationChannel channel) {
        channels.put(channel.channel(), channel);
    }

    /**
     * Delivers the code via the requested channel, falling back to file on error.
     *
     * @return the outcome, including the channel actually used.
     */
    public DeliveryResult dispatch(Channel requested, String recipient, String code, String operationId) {
        NotificationChannel channel = channels.get(requested);
        if (channel == null) {
            throw new IllegalArgumentException("Unsupported channel: " + requested);
        }

        if (requested == Channel.FILE) {
            channel.send(recipient, code, operationId);
            return new DeliveryResult(Channel.FILE, Channel.FILE, false, null);
        }

        try {
            channel.send(recipient, code, operationId);
            return new DeliveryResult(requested, requested, false, null);
        } catch (RuntimeException e) {
            log.warn("Delivery via {} failed ({}). Falling back to file sink.",
                    requested, e.getMessage());
            fileChannel.send(recipient, code, operationId);
            return new DeliveryResult(requested, Channel.FILE, true, e.getMessage());
        }
    }

    /** Outcome of a delivery attempt. */
    public record DeliveryResult(Channel requested, Channel deliveredVia,
                                 boolean fellBack, String error) {
    }
}
