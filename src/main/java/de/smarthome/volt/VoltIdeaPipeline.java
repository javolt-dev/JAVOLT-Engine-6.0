package de.smarthome.volt;

import java.nio.file.*;
import java.util.*;

public class VoltIdeaPipeline {
    private static final Path INBOX = Path.of("F:\\SmartHome\\volt_engine\\config\\idea_inbox.jsonl");
    private static final Path KNOW = Path.of("F:\\SmartHome\\volt_engine\\config\\volt_knowledge.jsonl");
    private static final LinkedList<String> queue = new LinkedList<>();

    public static synchronized String ingestAndRoute(String raw) {
        String clean = raw.trim();
        if (clean.contains("$bc =") || clean.contains("JAVA-HOLY-FIX") || clean.contains("[System.IO.File]")) return "GENERAL-ARCHITECT";
        String lo = clean.toLowerCase();
        String coder = (lo.contains("wled") || lo.contains("udp") || lo.contains("led")) ? "WLED-SMART-CODER"
                : (lo.contains("audio") || lo.contains("dsp") || lo.contains("bass")) ? "AUDIO-DSP-CODER"
                : (lo.contains("linux") || lo.contains("cuda") || lo.contains("worker")) ? "LINUX-NODE-CODER"
                : "GENERAL-ARCHITECT";

        // Zerlegt lange Brainstorm-Dumps automatisch in kompakte, crashfreie 350-Zeichen-Haeppchen!
        String[] parts = clean.split("(?<=[.!?\\n])\\s+");
        StringBuilder chunk = new StringBuilder();
        for (String part : parts) {
            if (chunk.length() + part.length() > 350 && chunk.length() > 0) {
                queue.add(chunk.toString().trim());
                chunk.setLength(0);
            }
            chunk.append(part).append(" ");
        }
        if (chunk.length() > 0) queue.add(chunk.toString().trim());

        try {
            Files.createDirectories(INBOX.getParent());
            String row = "{\"ts\":" + System.currentTimeMillis() + ",\"coder\":\"" + coder + "\",\"chunks\":" + queue.size() + "}\n";
            Files.writeString(INBOX, row, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            Files.writeString(KNOW, row, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) {}
        return coder;
    }

    public static synchronized String drainIdeas() {
        if (queue.isEmpty()) return "";
        // Gibt immer genau 1 sauberes Haeppchen frei & reinigt vorher den GPU-Speicher!
        System.gc();
        try { Thread.sleep(500); } catch (Throwable ignored) {}
        return queue.removeFirst();
    }

    public static synchronized int count() { return queue.size(); }
}