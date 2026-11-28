package com.carbontrack.ai;

/** Answers a question from a prepared context. Implementations throw when the model cannot be reached. */
public interface LlmClient {

    boolean isConfigured();

    String ask(String systemPrompt, String context, String question);
}
