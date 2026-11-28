package com.carbontrack.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OpenAiCompatibleLlmClientTest {

    private HttpServer server;
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> auth = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private int status = 200;
    private String reply = "{\"choices\":[{\"message\":{\"content\":\" Switch to solar. \"}}]}";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] out = reply.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private OpenAiCompatibleLlmClient client() {
        return new OpenAiCompatibleLlmClient("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/", "secret-key",
                "test-model");
    }

    @Test
    void notConfiguredUnlessAllThreeSettingsAreSet() {
        assertFalse(new OpenAiCompatibleLlmClient("", "k", "m").isConfigured());
        assertFalse(new OpenAiCompatibleLlmClient("http://x", "", "m").isConfigured());
        assertFalse(new OpenAiCompatibleLlmClient("http://x", "k", "").isConfigured());
        assertTrue(client().isConfigured());
    }

    @Test
    void sendsChatCompletionsRequestAndReturnsTheTrimmedAnswer() {
        String answer = client().ask("system text", "the context", "the question");

        assertEquals("Switch to solar.", answer);
        assertEquals("/v1/chat/completions", path.get());
        assertEquals("Bearer secret-key", auth.get());
        assertTrue(body.get().contains("\"model\":\"test-model\""));
        assertTrue(body.get().contains("system text"));
        assertTrue(body.get().contains("the context") && body.get().contains("the question"));
    }

    @Test
    void failsOnNon200WithoutLeakingTheKey() {
        status = 401;
        reply = "{\"error\":\"bad key\"}";

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> client().ask("s", "c", "q"));
        assertTrue(e.getMessage().contains("401"));
        assertFalse(e.getMessage().contains("secret-key"));
    }

    @Test
    void failsWhenTheAnswerIsEmpty() {
        reply = "{\"choices\":[{\"message\":{\"content\":\"\"}}]}";

        assertThrows(IllegalStateException.class, () -> client().ask("s", "c", "q"));
    }
}
