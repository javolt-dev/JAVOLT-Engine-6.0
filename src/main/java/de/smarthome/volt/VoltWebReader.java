package de.smarthome.volt;

import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class VoltWebReader {
    public static String searchTopic(String topic) {
        try {
            String q = URLEncoder.encode(topic.trim(), StandardCharsets.UTF_8);
            HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(6)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://duckduckgo.com" + q))
                    .header("User-Agent", "Mozilla/6.0 (Windows NT 10.0; Win64; x64)")
                    .timeout(Duration.ofSeconds(8)).GET().build();
            String html = client.send(req, HttpResponse.BodyHandlers.ofString()).body();
            String text = html.replaceAll("(?is)<script.*?>.*?</script>", " ")
                    .replaceAll("(?is)<style.*?>.*?</style>", " ")
                    .replaceAll("<[^>]+>", " ")
                    .replaceAll("&nbsp;|&#160;|&amp;|&quot;", " ")
                    .replaceAll("\\s+", " ").trim();
            int start = text.indexOf("DuckDuckGo");
            if (start > 0 && text.length() > start + 40) text = text.substring(start + 15);
            return text.length() > 1500 ? text.substring(0, 1500) : text;
        } catch (Exception e) {
            return "";
        }
    }
}