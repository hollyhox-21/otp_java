package org.example.http;

/**
 * Per-request, per-thread holder for the authenticated caller, used by the
 * access log in {@link BaseHandler}.
 *
 * <p>Note: {@code HttpExchange.getAttribute/setAttribute} cannot be used for
 * this — in {@code com.sun.net.httpserver} those attributes are stored on the
 * shared {@code HttpContext}, so a value set during one request would leak into
 * later requests on the same context. Each request is handled on a single
 * thread, so a {@link ThreadLocal} (cleared in a finally block) is correct.
 */
public final class RequestContext {

    private static final ThreadLocal<String> PRINCIPAL = new ThreadLocal<>();

    private RequestContext() {
    }

    public static void setPrincipal(String principal) {
        PRINCIPAL.set(principal);
    }

    public static String principal() {
        return PRINCIPAL.get();
    }

    public static void clear() {
        PRINCIPAL.remove();
    }
}
