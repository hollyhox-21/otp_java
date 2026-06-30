package org.example;

import org.example.config.AppConfig;
import org.example.dao.OtpCodeDao;
import org.example.dao.OtpConfigDao;
import org.example.dao.UserDao;
import org.example.db.Database;
import org.example.db.SchemaInitializer;
import org.example.http.HttpServerBootstrap;
import org.example.http.SecurityContext;
import org.example.http.handler.AdminHandler;
import org.example.http.handler.AuthHandler;
import org.example.http.handler.OtpHandler;
import org.example.service.AdminService;
import org.example.service.AuthService;
import org.example.service.JwtService;
import org.example.service.OtpExpiryScheduler;
import org.example.service.OtpService;
import org.example.service.PasswordEncoder;
import org.example.service.notification.NotificationDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Application entry point. Wires the three layers (API → service → DAO),
 * initializes the database, starts the expiry scheduler and the HTTP server.
 */
public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.load();

        // --- Infrastructure ---
        Database database = new Database(config);
        new SchemaInitializer(database, config).initialize();

        // --- DAO layer ---
        UserDao userDao = new UserDao(database);
        OtpConfigDao otpConfigDao = new OtpConfigDao(database);
        OtpCodeDao otpCodeDao = new OtpCodeDao(database);

        // --- Service layer ---
        PasswordEncoder passwordEncoder = new PasswordEncoder();
        JwtService jwtService = new JwtService(config);
        NotificationDispatcher dispatcher = new NotificationDispatcher();

        AuthService authService = new AuthService(userDao, passwordEncoder, jwtService);
        AdminService adminService = new AdminService(otpConfigDao, userDao);
        OtpService otpService = new OtpService(otpCodeDao, otpConfigDao, dispatcher);

        OtpExpiryScheduler expiryScheduler = new OtpExpiryScheduler(
                otpCodeDao, config.getInt("otp.expiry.intervalSeconds", 30));
        expiryScheduler.start();

        // --- API layer ---
        SecurityContext security = new SecurityContext(jwtService);
        AuthHandler authHandler = new AuthHandler(authService);
        AdminHandler adminHandler = new AdminHandler(adminService, security);
        OtpHandler otpHandler = new OtpHandler(otpService, security);

        HttpServerBootstrap server = new HttpServerBootstrap(
                config.getInt("server.port", 8080), authHandler, adminHandler, otpHandler);
        server.start();

        // --- Graceful shutdown ---
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down...");
            server.close();
            expiryScheduler.close();
            database.close();
        }, "shutdown-hook"));

        log.info("OTP service is up. Press Ctrl+C to stop.");
        Thread.currentThread().join();
    }
}
