package org.example.service.notification;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.example.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Properties;

/**
 * Sends OTP codes by email over SMTP using Jakarta Mail (Angus Mail).
 * Configured by {@code email.properties}; defaults target the GreenMail emulator.
 */
public class EmailNotificationChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationChannel.class);

    private final Session session;
    private final String fromEmail;

    public EmailNotificationChannel() {
        Properties config = AppConfig.readClasspath("email.properties");
        String username = config.getProperty("email.username");
        String password = config.getProperty("email.password");
        this.fromEmail = config.getProperty("email.from");

        boolean auth = Boolean.parseBoolean(config.getProperty("mail.smtp.auth", "false"));
        if (auth) {
            this.session = Session.getInstance(config, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(username, password);
                }
            });
        } else {
            this.session = Session.getInstance(config);
        }
    }

    @Override
    public Channel channel() {
        return Channel.EMAIL;
    }

    @Override
    public void send(String recipient, String code, String operationId) {
        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(fromEmail));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(recipient));
            message.setSubject("Your OTP Code");
            message.setText("Your verification code is: " + code
                    + (operationId != null ? "\nOperation: " + operationId : ""));
            Transport.send(message);
            log.info("OTP code sent by email to {}", recipient);
        } catch (MessagingException e) {
            throw new RuntimeException("Failed to send email to " + recipient, e);
        }
    }
}
