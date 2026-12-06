package de.smarthome.volt;

import com.sun.net.httpserver.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class VoltPichuStream {
    private static boolean started = false;
    private static final List<String> chatLog = Collections.synchronizedList(new ArrayList<>());
    private static volatile String pichuStatus = "LAUSCHT AUF BEFEHL ('COMPUTER ...')";
    private static volatile boolean pichuSpeaking = false;

    public static void addLog(String msg) {
        String t = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        chatLog.add(0, "[" + t + "] " + msg);
        if (chatLog.size() > 8) chatLog.remove(chatLog.size() - 1);
    }

    public static synchronized void start() {
        if (started) return;
        started = true;
        addLog("PIKACHU: UDP-Vektor-HUD & NVMe-Link aktiv.");
        new Thread(() -> {
            try (DatagramSocket udp = new DatagramSocket()) {
                InetAddress pichuAddr = InetAddress.getByName("192.168.178.31");
                HttpServer srv = HttpServer.create(new InetSocketAddress(8098), 0);
                srv.createContext("/event", ex -> {
                    String q = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim();
                    if (!q.isEmpty()) {
                        if (q.startsWith("STATE:")) {
                            pichuSpeaking = q.contains("SPEAK");
                            pichuStatus = q.substring(6);
                        } else {
                            addLog(q);
                            try {
                                Files.writeString(Path.of("F:\\SmartHome\\pichu_nvme\\pichu_events.log"),
                                    LocalTime.now() + " | " + q + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                            } catch (Throwable ignored) {}
                        }
                    }
                    ex.sendResponseHeaders(200, 2); ex.getResponseBody().write("OK".getBytes()); ex.close();
                });
                srv.start();

                while (true) {
                    StringBuilder sb = new StringBuilder();
                    sb.append(pichuSpeaking ? "1" : "0").append("|").append(pichuStatus).append("|");
                    synchronized (chatLog) { sb.append(String.join("~", chatLog)); }
                    byte[] data = sb.toString().getBytes(StandardCharsets.UTF_8);
                    udp.send(new DatagramPacket(data, data.length, pichuAddr, 9878));
                    Thread.sleep(100);
                }
            } catch (Throwable ignored) {}
        }).start();
    }
}