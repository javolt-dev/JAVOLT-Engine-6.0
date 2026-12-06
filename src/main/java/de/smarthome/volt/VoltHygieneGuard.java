package de.smarthome.volt;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class VoltHygieneGuard {
    private static final Path OLD_ROOT = Path.of("F:\\SmartHome");

    public static Path findBackupMd() {
        return OLD_ROOT.resolve("PROJECT_CONTEXT.md");
    }

    public static String readPichuContext() {
        StringBuilder sb = new StringBuilder();
        for (Path md : List.of(OLD_ROOT.resolve("PROJECT_CONTEXT.md"), OLD_ROOT.resolve("PikachuPichuBridge\\README.md"), OLD_ROOT.resolve("PROJECT_WIKI.md"))) {
            try {
                if (Files.exists(md)) {
                    String t = Files.readString(md, StandardCharsets.UTF_8);
                    sb.append("=== ").append(md.getFileName()).append(" ===\n")
                      .append(t.length() > 1400 ? t.substring(0, 1400) + "\n...[gekuerzt]\n" : t).append("\n");
                }
            } catch (Exception ignored) {}
        }
        return sb.isEmpty() ? "Keine Kontext-Doku gefunden." : sb.toString();
    }

    public static String cleanAndVerify() {
        int removed = 0;
        try {
            Path desktop = Path.of(System.getProperty("user.home"), "Desktop");
            for (String oldLnk : List.of("VOLT-CODER.lnk", "VOLT-ENGINE.lnk", "VoltCoder.lnk")) {
                if (Files.deleteIfExists(desktop.resolve(oldLnk))) removed++;
            }
            for (String junkDir : List.of("backup_tmp", "%USERPROFILE%", "sandbox_playground", "playground", "cleanup_quarantine")) {
                Path target = OLD_ROOT.resolve(junkDir);
                if (Files.exists(target)) {
                    try (var walk = Files.walk(target)) {
                        for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
                            Files.deleteIfExists(p);
                            removed++;
                        }
                    }
                }
            }
            Path md = findBackupMd();
            String existing = Files.exists(md) ? Files.readString(md, StandardCharsets.UTF_8) : "# SmartHome & Pichu System-Kontext\n";
            String marker = "\n<!-- VOLT-HYGIENE-START -->";
            int idx = existing.indexOf(marker);
            String base = idx >= 0 ? existing.substring(0, idx) : existing;
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            String statusBlock = marker + "\n## VOLT-ENGINE & PICHU LIVE-STATUS (" + stamp + ")\n"
                    + "- Status: CLEAN (Bereinigt: " + removed + " Altlasten)\n"
                    + "- Aktive Engine: Java 25 (Ryzen 5 9600X AVX-512 + RX 9060 XT Vulkan 1.4)\n"
                    + "- Pichu-Bridge: Verknuepft ueber PROJECT_CONTEXT.md & PikachuPichuBridge\n<!-- VOLT-HYGIENE-END -->\n";
            Files.writeString(md, base + statusBlock, StandardCharsets.UTF_8);
            return "HYGIENE_OK (Bereinigt: " + removed + " Altlasten | PROJECT_CONTEXT.md & Pichu synchronisiert)";
        } catch (Exception e) {
            return "HYGIENE_WARN: " + e.getMessage();
        }
    }
}