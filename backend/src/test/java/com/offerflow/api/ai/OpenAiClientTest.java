package com.offerflow.api.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class OpenAiClientTest {

    @Test
    void sendsChatCompletionRequestAndReturnsMessageContent() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        server.createContext("/v1/chat/completions", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String content = "{\"summary\":\"ok\",\"questions\":[{\"question\":\"q\",\"intent\":\"i\"}],\"tips\":[\"t\"]}";
            String response = "{\"choices\":[{\"message\":{\"content\":\""
                    + content.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}}]}";
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        });
        server.start();
        try {
            AiProperties properties = new AiProperties(
                    "openai", "http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                    "test-key", "test-model", 5, 10);
            OpenAiClient client = new OpenAiClient(properties, new ObjectMapper());

            String content = client.complete("system prompt", "user prompt");

            assertTrue(content.contains("\"summary\":\"ok\""));
            assertEquals("Bearer test-key", authorization.get());
            assertTrue(requestBody.get().contains("\"model\":\"test-model\""));
            assertTrue(requestBody.get().contains("system prompt"));
            assertTrue(requestBody.get().contains("user prompt"));
        } finally {
            server.stop(0);
        }
    }
}
