package de.smarthome.volt;

import java.nio.file.*;
import java.util.regex.*;

public class VoltCoderRouter {
    private static final Path SKILLS = Path.of("F:\\SmartHome\\volt_engine\\config\\learned_skills.jsonl");
    public static volatile String activeProfile = "GENERAL-ARCHITECT";

    public static String dispatchTask(String coderName, String prompt, boolean autoApply) {
        try {
            String cleanPrompt = prompt.replaceAll("(?is):native:\\s*", "").trim();
            String pLo = cleanPrompt.toLowerCase();
            boolean shouldBuild = autoApply || pLo.contains("bau") || pLo.startsWith("go") || cleanPrompt.contains("// FILE:");
            long t0 = System.nanoTime();

            String roleHint = getRoleSystemHint(activeProfile);
            String learnedHint = loadLearnedRules();
            String effectivePrompt = shouldBuild
                    ? (roleHint + "\n" + (learnedHint.isEmpty() ? "" : "Gelernte Projekt-Regeln:\n" + learnedHint + "\n") + "WICHTIG: Schreibe NUR reinen, kurzen Java-25-Code (max 60 Zeilen, kein Markdown!). WICHTIG: Schreibe NUR reinen, kurzen Java-25-Code (max 60 Zeilen, kein Markdown!). Aufgabe:\n" + cleanPrompt)
                    : (roleHint + "\nAntworte in maximal 2 kurzen Saetzen auf Deutsch.\nFrage: " + cleanPrompt + "\nAntwort:");

                    String low = cleanPrompt.toLowerCase();
        if (low.contains("pichu") && (low.contains("display") || low.contains("couch") || low.contains("hud"))) {
            try {
                new ProcessBuilder("ssh", "-o", "StrictHostKeyChecking=no", "root@192.168.178.31", "systemctl restart pichu-hud.service").start();
                VoltPichuStream.addLog("PIKACHU: Pichu Couch-Display geoeffnet!");
            } catch (Throwable ignored) {}
            return "[PICHU COUCH-DISPLAY AKTIVIERT] Das 100-Byte-UDP-Vektor-HUD wurde auf deinem Sony VAIO (192.168.178.31) frisch geoeffnet und nach vorne geholt!";
        }
 String reply = VoltTransformerForward.generateNative(effectivePrompt, shouldBuild ? 320 : 55);
            String auditResult = "AUTARK_CHAT_ONLY";

            if (shouldBuild) {
                Matcher m = Pattern.compile("([A-Za-z0-9_]+\\.java)").matcher(cleanPrompt + "\n" + reply);
                String fileName = m.find() ? m.group(1) : "VoltAutoModule.java";
                String clean = extractJava(reply);
                auditResult = VoltAuditor.safeWriteAny(fileName, clean);

                if (auditResult.startsWith("SANDBOX_REJECTED:")) {
                    String healPrompt = "Behebe diesen Java-Compiler-Fehler (" + auditResult + ") in folgendem Code. Antworte NUR mit dem vollstaendigen korrigierten Java-Code:\n" + clean;
                    reply = VoltTransformerForward.generateNative(healPrompt, 1200);
                    clean = extractJava(reply);
                    auditResult = VoltAuditor.safeWriteAny(fileName, clean) + " [AUTO-HEALED]";
                }
                if (auditResult.startsWith("SANDBOX_PASSED")) {
                    learnSkill(activeProfile, fileName, cleanPrompt, clean);
                }
            }

            long ms = (System.nanoTime() - t0) / 1_000_000L;
            String badge = "[" + activeProfile + " | ZEN-5 + RX-9060-XT | " + ms + " ms]\n";
            return "{\"coder\":" + jsonEscape(activeProfile) + ",\"audit\":" + jsonEscape(auditResult) + ",\"output\":" + jsonEscape(badge + reply) + "}";
        } catch (Exception e) {
            return "{\"error\":" + jsonEscape(e.getMessage()) + "}";
        }
    }

    private static String getRoleSystemHint(String profile) {
        return switch (profile) {
            case "WLED-SMART-CODER" -> "Rolle: Spezialisierter Java-25-SmartHome- & UDP/MQTT/WLED-Echtzeit-Entwickler (Port 21324 DRGB, zero external deps).";
            case "AUDIO-DSP-CODER" -> "Rolle: Spezialisierter Java-25-Echtzeit-Audio-DSP-Entwickler (Vector API SIMD, Biquad-Weichen, Bi-Amping Yamaha + Magnat).";
            case "LINUX-NODE-CODER" -> "Rolle: Spezialisierter JAVOLT-OS Linux-Worker- & OpenCL/CUDA-Systementwickler (headless, systemd, sockets).";
            default -> "Rolle: Java-25-Senior-Systemarchitekt fuer JAVOLT OS (zero external dependencies, package de.smarthome.volt).";
        };
    }

    private static void learnSkill(String role, String fileName, String task, String code) {
        try {
            Files.createDirectories(SKILLS.getParent());
            String sigs = code.lines().filter(l -> l.contains("public ") && l.contains("(")).limit(4).reduce("", (a, b) -> a + " " + b.trim());
            String entry = "{\"role\":\"" + role + "\",\"file\":\"" + fileName + "\",\"task\":\"" + task.replace("\"", "'").replace("\n", " ") + "\",\"sigs\":\"" + sigs.replace("\"", "'") + "\"}\n";
            Files.writeString(SKILLS, entry, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) {}
    }

    private static String loadLearnedRules() {
        try {
            if (!Files.exists(SKILLS)) return "";
            var lines = Files.readAllLines(SKILLS);
            int from = Math.max(0, lines.size() - 6);
            return String.join("\n", lines.subList(from, lines.size()));
        } catch (Throwable e) { return ""; }
    }

    private static String extractJava(String reply) {
        int f1 = reply.indexOf("```");
        int f2 = f1 >= 0 ? reply.indexOf("```", f1 + 3) : -1;
        String clean = (f1 >= 0 && f2 > f1) ? reply.substring(f1 + 3, f2).replaceFirst("^[a-zA-Z]+\\s*", "").trim() : reply;
        int pkgIdx = clean.indexOf("package ");
        if (pkgIdx < 0) pkgIdx = clean.indexOf("import ");
        if (pkgIdx < 0) pkgIdx = clean.indexOf("public ");
        if (pkgIdx > 0) clean = clean.substring(pkgIdx);
        int lastBrace = clean.lastIndexOf('}');
        if (lastBrace > 0) clean = clean.substring(0, lastBrace + 1);
        return clean;
    }

    private static String jsonEscape(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "").replace("\n", "\\n") + "\"";
    }
}