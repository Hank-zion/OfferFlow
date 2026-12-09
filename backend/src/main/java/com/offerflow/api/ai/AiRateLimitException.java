package com.offerflow.api.ai;

/** Thrown when one user sends too many AI requests in the current window. */
public class AiRateLimitException extends RuntimeException {
    public AiRateLimitException() {
        super("AI 请求过于频繁，请稍后再试。");
    }
}
