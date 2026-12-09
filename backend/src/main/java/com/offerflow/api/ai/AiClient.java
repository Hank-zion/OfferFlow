package com.offerflow.api.ai;

/** A small abstraction so the business layer never knows whether a real model is configured. */
public interface AiClient {

    boolean enabled();

    /** Returns the model message content; callers must validate/parse it. */
    String complete(String systemPrompt, String userPrompt);
}
