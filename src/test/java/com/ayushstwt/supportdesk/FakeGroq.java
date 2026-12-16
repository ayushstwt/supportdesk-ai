package com.ayushstwt.supportdesk;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** A local stand-in for Groq that records what the real client sends. */
class FakeGroq implements AutoCloseable {

    final List<String> requests = new CopyOnWriteArrayList<>();
    volatile int status = 200;
    volatile String reply = "Noted.";
    /** Whether replies report 11 prompt and 7 completion tokens. */
    volatile boolean reportUsage = true;
    /** When set, replies wait until the latch is opened. */
    volatile CountDownLatch gate;

    private final HttpServer server;

    FakeGroq() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(request);
            // Like Groq, refuse a request that sends a model's reasoning back to it
            int code = request.contains("\"reasoning_content\"") ? 400 : status;
            CountDownLatch waitFor = gate;
            if (waitFor != null) {
                try {
                    waitFor.await(20, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] body = (code == 200 ? """
                    {"id":"1","object":"chat.completion","created":1,"model":"test-model","choices":[
                     {"index":0,"finish_reason":"stop","message":{"role":"assistant","content":"%s",
                     "reasoning":"HiddenReasoning about the reference data"}}]%s}"""
                    .formatted(reply, reportUsage
                            ? ",\"usage\":{\"prompt_tokens\":11,\"completion_tokens\":7,\"total_tokens\":18}" : "") : "{\"error\":{\"message\":\"down\",\"type\":\"x\"}}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(code, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
    }

    String baseUrl() {
        return "http://localhost:" + server.getAddress().getPort() + "/openai/v1";
    }

    void reset() {
        requests.clear();
        status = 200;
        reply = "Noted.";
        reportUsage = true;
        gate = null;
    }

    String lastRequest() {
        return requests.get(requests.size() - 1);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
