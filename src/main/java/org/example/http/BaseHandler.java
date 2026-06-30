package org.example.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.example.service.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/**
 * Base for all handlers: centralizes error translation so subclasses can throw
 * {@link ApiException} (or let bad input bubble up) and get a clean JSON error.
 */
public abstract class BaseHandler implements HttpHandler {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    @Override
    public final void handle(HttpExchange exchange) throws IOException {
        long startNs = System.nanoTime();
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String query = exchange.getRequestURI().getQuery();
        String client = exchange.getRemoteAddress() != null
                ? exchange.getRemoteAddress().getAddress().getHostAddress() : "?";

        // Access log: every incoming request is logged on arrival...
        log.info("--> {} {}{} from {}", method, path, query != null ? "?" + query : "", client);
        try {
            route(exchange);
        } catch (ApiException e) {
            HttpUtils.sendError(exchange, e.getStatusCode(), e.getMessage());
        } catch (IllegalArgumentException e) {
            HttpUtils.sendError(exchange, 400, e.getMessage());
        } catch (Exception e) {
            log.error("Unhandled error while processing {} {}", method, path, e);
            HttpUtils.sendError(exchange, 500, "Internal server error");
        } finally {
            // ...and again on completion, with status, caller and duration.
            long ms = (System.nanoTime() - startNs) / 1_000_000;
            String principal = RequestContext.principal();
            log.info("<-- {} {} -> {} [{}] {} ms", method, path,
                    exchange.getResponseCode(),
                    principal != null ? principal : "anonymous", ms);
            RequestContext.clear();
        }
    }

    /** Subclasses implement routing/handling here; may throw to signal errors. */
    protected abstract void route(HttpExchange exchange) throws IOException;

    /** Rejects any method other than the expected one with 405. */
    protected void requireMethod(HttpExchange exchange, String method) {
        if (!exchange.getRequestMethod().equalsIgnoreCase(method)) {
            throw new ApiException(405, "Method not allowed");
        }
    }
}
