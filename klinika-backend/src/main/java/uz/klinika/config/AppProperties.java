package uz.klinika.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** application.yml dagi "app.*" sozlamalari. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String zone,
        Jwt jwt,
        Booking booking,
        Cors cors,
        Init init,
        Mail mail
) {
    public record Mail(boolean enabled, String from, String siteUrl) {
    }

    public record Jwt(String secret, long expirationMinutes) {
    }

    public record Booking(int cancelMinHours, int maxDaysAhead) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Init(String adminEmail, String adminPassword, boolean demoData) {
    }
}
