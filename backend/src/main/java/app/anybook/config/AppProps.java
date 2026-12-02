package app.anybook.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProps(String frontendUrl, String allowedEmails, R2 r2, Translate translate) {
    public record R2(String accountId, String accessKey, String secretKey, String bucket, int urlTtlMinutes) {}
    public record Translate(String googleApiKey, String target) {}

    public List<String> allowedEmailList() {
        if (allowedEmails == null || allowedEmails.isBlank()) return List.of();
        return Arrays.stream(allowedEmails.split(",")).map(String::trim).map(String::toLowerCase)
                .filter(s -> !s.isEmpty()).toList();
    }
}
