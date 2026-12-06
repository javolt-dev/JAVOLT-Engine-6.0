package de.smarthome.volt;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class VoltServer {
    public static void startServer(int port) throws Exception {
        System.out.println("=== VOLT-ENGINE HTTP SERVER & GGUF TOKENIZER (Port " + port + ") ===");
        Path blobsDir = Path.of("F:\\SmartHome\\volt_models\\blobs");
        Path largestBlob = Files.list(blobsDir)
                .filter(p -> p.getFileName().toString().startsWith("sha256-"))
                .max(Comparator.comparingLong(p -> p.toFile().length()))
                .orElseThrow();

        long t0 = System.nanoTime();
        GgufTokenizer tokenizer = new GgufTokenizer();
        tokenizer.loadFromGguf(largestBlob);
        double loadMs = (System.nanoTime() - t0) / 1e6;

        String sample = "VOLT-ENGINE online auf Ryzen 5 9600X und RX 9060 XT!";
        List<Integer> tokens = tokenizer.encodeSimple(sample);
        String decoded = tokenizer.decode(tokens);

        System.out.printf(" -> Vokabular geladen: %,d Tokens in %.2f ms%n", tokenizer.vocabSize(), loadMs);
        System.out.printf(" -> Tokenizer-Test: %d Tokens %s -> \"%s\"%n", tokens.size(), tokens, decoded);

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/status", ex -> {
            String json = String.format(Locale.US,
                    "{\"engine\":\"VOLT-ENGINE\",\"port\":%d,\"vocab\":%d,\"cpu\":\"Ryzen 5 9600X (AVX-512)\",\"gpu\":\"RX 9060 XT (Vulkan 1.4)\"}",
                    port, tokenizer.vocabSize());
            byte[] resp = json.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        });

        server.createContext("/api/tokenize", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            List<Integer> ids = tokenizer.encodeSimple(body);
            String json = "{\"count\":" + ids.size() + ",\"tokens\":" + ids + "}";
            byte[] resp = json.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        });

                server.createContext("/api/coder", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String coder = body.contains("\"coder\":\"VoltShader\"") ? "VoltShader"
                         : body.contains("\"coder\":\"VoltHome\"") ? "VoltHome" : "VoltJava";
            boolean apply = body.contains("\"apply\":true");
            String prompt = body.replaceAll("(?s).*\"prompt\"\\s*:\\s*\"([^\"]+)\".*", "$1");
            String json = VoltCoderRouter.dispatchTask(coder, prompt, apply);
            byte[] resp = json.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        });

        server.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        System.out.println(" -> HTTP-API aktiv auf http://127.0.0.1:" + port + "/status (Java 25 Virtual Threads)");
    }
}