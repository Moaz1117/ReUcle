import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/** Minimal HTTP runtime shared by all services: /health, /ready, /info, /metrics. */
public final class ServiceServer {
    public interface Route { String handle(Map<String, String> query) throws Exception; }

    private final String name = env("SERVICE_NAME", "service");
    private final String version = env("APP_VERSION", "v1");
    private final AtomicLong requests = new AtomicLong();
    private final AtomicLong errors = new AtomicLong();
    private final HttpServer server;

    public ServiceServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(Integer.parseInt(env("PORT", "8080"))), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));
        probe("/health", "application/json", () -> "{\"status\":\"UP\"}");
        probe("/ready", "application/json", () -> "{\"status\":\"READY\"}");
        probe("/metrics", "text/plain; version=0.0.4", this::metrics);
        route("GET", "/info", q -> "{\"service\":\"" + name + "\",\"version\":\"" + version + "\"}");
    }

    public void route(String method, String path, Route route) {
        server.createContext(path, ex -> {
            requests.incrementAndGet();
            try {
                if (!ex.getRequestURI().getPath().equals(path)) { fail(ex, 404, "Not found"); return; }
                if (!ex.getRequestMethod().equals(method)) { fail(ex, 405, "Use " + method); return; }
                send(ex, 200, "application/json", route.handle(query(ex)));
            } catch (NoSuchElementException e) {
                fail(ex, 404, e.getMessage());
            } catch (IllegalArgumentException | NullPointerException e) {
                fail(ex, 400, e.getMessage());
            } catch (Exception e) {
                fail(ex, 409, e.getMessage());
            }
        });
    }

    public void start() {
        server.start();
        System.out.println(name + " " + version + " listening on " + server.getAddress().getPort());
    }

    private void probe(String path, String type, java.util.function.Supplier<String> body) {
        server.createContext(path, ex -> send(ex, 200, type, body.get()));
    }

    private String metrics() {
        var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        var mem = ManagementFactory.getMemoryMXBean();
        String l = "{service=\"" + name + "\"}";
        return "# TYPE http_requests_total counter\nhttp_requests_total" + l + " " + requests.get() + "\n"
             + "# TYPE http_errors_total counter\nhttp_errors_total" + l + " " + errors.get() + "\n"
             + "# TYPE jvm_memory_used_bytes gauge\njvm_memory_used_bytes" + l + " "
             + (mem.getHeapMemoryUsage().getUsed() + mem.getNonHeapMemoryUsage().getUsed()) + "\n"
             + "# TYPE process_cpu_seconds_total counter\nprocess_cpu_seconds_total" + l + " "
             + os.getProcessCpuTime() / 1e9 + "\n"
             + "# TYPE process_uptime_seconds gauge\nprocess_uptime_seconds" + l + " "
             + ManagementFactory.getRuntimeMXBean().getUptime() / 1000.0 + "\n";
    }

    private void fail(HttpExchange ex, int code, String message) throws IOException {
        errors.incrementAndGet();
        String safe = String.valueOf(message).replace("\\", "\\\\").replace("\"", "'");
        send(ex, code, "application/json", "{\"error\":\"" + safe + "\"}");
    }

    private static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(code, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    private static Map<String, String> query(HttpExchange ex) {
        Map<String, String> map = new HashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null) return map;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) map.put(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        return map;
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
