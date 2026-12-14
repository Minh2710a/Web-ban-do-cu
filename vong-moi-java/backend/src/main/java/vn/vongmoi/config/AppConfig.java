package vn.vongmoi.config;

import java.nio.file.Path;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Environment settings shared by the single application process. */
@Component
public final class AppConfig {
    public final String host;
    public final int port;
    public final boolean demo = Boolean.parseBoolean(env("DEMO_MODE", "true"));
    public final boolean secureCookie = Boolean.parseBoolean(env("COOKIE_SECURE", "false"));
    public final String publicOrigin = env("PUBLIC_ORIGIN", "");
    public final Path dataFile = ProjectPaths.resolve(env("VONGMOI_DATA", "database/json")).resolve("store.json");

    public AppConfig(Environment environment) {
        host = environment.getProperty("server.address", "127.0.0.1");
        port = environment.getProperty("server.port", Integer.class, 8080);
        if (demo && !host.equals("127.0.0.1") && !host.equals("localhost")) {
            throw new IllegalStateException("DEMO_MODE=true chỉ được chạy trên loopback.");
        }
    }

    public static String env(String key, String fallback) {
        return System.getenv().getOrDefault(key, fallback);
    }
}
