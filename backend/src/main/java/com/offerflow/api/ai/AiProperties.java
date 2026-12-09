package com.offerflow.api.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
        String provider,
        String baseUrl,
        String apiKey,
        String model,
        int timeoutSeconds,
        int rateLimitPerMinute
) {
    public AiProperties {
        if (provider == null || provider.isBlank()) provider = "auto";
        if (baseUrl == null || baseUrl.isBlank()) baseUrl = "https://api.openai.com/v1";
        if (apiKey == null) apiKey = "";
        if (model == null || model.isBlank()) model = "gpt-4o-mini";
        if (timeoutSeconds <= 0) timeoutSeconds = 20;
        if (rateLimitPerMinute <= 0) rateLimitPerMinute = 10;
    }
}
