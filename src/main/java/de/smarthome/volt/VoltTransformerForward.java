package de.smarthome.volt;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class VoltTransformerForward {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

    public static void ensureLoaded() throws Exception {
        ProcessBuilder pb = new ProcessBuilder("cmd.exe", "/c", "F:\\SmartHome\\volt_engine\\gpu_core\\start_rx9060xt.bat");
        pb.start();
    }

    public static synchronized String generateNative(String prompt, int maxNewTokens) {
        try {
            String safePrompt = prompt.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "").replace("\n", "\\n");
            String json = "{\"messages\":[{\"role\":\"system\",\"content\":\"Du bist JAVOLT 6.0 (VOLT-PARTNER), die lokale Smart-Home-KI auf dem Hauptrechner PIKACHU (Ryzen 5 9600X + RX 9060 XT). PICHU (192.168.178.31) ist der Sony-VAIO-Couch-Satellit mit 100-Byte-UDP-HUD und Sprachsteuerung. Antworte IMMER auf Deutsch, kurz und direkt ohne englisches Nachdenken.\"},{\"role\":\"user\",\"content\":\""
                    + safePrompt + "\"}],\"max_tokens\":" + maxNewTokens + ",\"temperature\":0.7}";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("http://127.0.0.1:8089/v1/chat/completions"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(30))
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            String body = resp.body();
            int idx = body.indexOf("\"content\":\""); int off = 11; if (idx < 0 || body.substring(idx + 11).startsWith("\"")) { int rIdx = body.indexOf("\"reasoning_content\":\""); if (rIdx >= 0) { idx = rIdx; off = 21; } }
            if (idx < 0) return "RX-9060-XT laedt Modell in VRAM... Bitte in 3 Sekunden nochmal senden.";
            int start = idx + off;
            StringBuilder sb = new StringBuilder();
            boolean esc = false;
            for (int i = start; i < body.length(); i++) {
                char c = body.charAt(i);
                if (esc) {
                    if (c == 'n') sb.append('\n');
                    else if (c == 't') sb.append('\t');
                    else sb.append(c);
                    esc = false;
                } else if (c == '\\') esc = true;
                else if (c == '"') break;
                else sb.append(c);
            }
            return sb.toString().trim();
        } catch (Exception e) {
            try { ensureLoaded(); } catch (Exception ignored) {}
            return "RX-9060-XT Vulkan-Core startet gerade (3s)... Bitte nochmal senden!";
        }
    }
}

