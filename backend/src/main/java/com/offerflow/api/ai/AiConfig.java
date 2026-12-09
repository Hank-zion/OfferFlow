package com.offerflow.api.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class AiConfig {

    private static final Logger log = LoggerFactory.getLogger(AiConfig.class);

    @Bean
    AiClient aiClient(AiProperties properties, ObjectMapper objectMapper) {
        boolean mock = "mock".equalsIgnoreCase(properties.provider());
        if (mock || properties.apiKey().isBlank()) {
            log.info("AI module running in local fallback mode (no API key configured)");
            return new DisabledAiClient();
        }
        log.info("AI module running with remote provider, model={}", properties.model());
        return new OpenAiClient(properties, objectMapper);
    }

    static final class DisabledAiClient implements AiClient {
        @Override
        public boolean enabled() {
            return false;
        }

        @Override
        public String complete(String systemPrompt, String userPrompt) {
            throw new AiUnavailableException("AI provider is not configured");
        }
    }
}
