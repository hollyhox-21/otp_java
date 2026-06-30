package org.example.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.example.http.handler.AdminHandler;
import org.example.http.handler.AuthHandler;
import org.example.http.handler.OtpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.Executors;

/** Builds and runs the {@link HttpServer}, wiring contexts to handlers. */
public class HttpServerBootstrap implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(HttpServerBootstrap.class);

    private final HttpServer server;

    public HttpServerBootstrap(int port,
                               AuthHandler authHandler,
                               AdminHandler adminHandler,
                               OtpHandler otpHandler) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        // Prefix-matched contexts; each handler dispatches by sub-path internally.
        server.createContext("/api/auth", authHandler);
        server.createContext("/api/admin", adminHandler);
        server.createContext("/api/otp", otpHandler);
        server.createContext("/health", HttpServerBootstrap::health);
        server.setExecutor(Executors.newFixedThreadPool(
                Math.max(4, Runtime.getRuntime().availableProcessors() * 2)));
    }

    public void start() {
        server.start();
        log.info("HTTP server started on port {}", server.getAddress().getPort());
    }

    @Override
    public void close() {
        server.stop(0);
        log.info("HTTP server stopped");
    }

    private static void health(HttpExchange exchange) throws IOException {
        HttpUtils.sendJson(exchange, 200, Map.of("status", "UP"));
    }
}
