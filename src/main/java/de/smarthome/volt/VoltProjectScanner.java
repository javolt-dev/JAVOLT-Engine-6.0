package de.smarthome.volt;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.stream.Collectors;

public class VoltProjectScanner {
    private static final Path SRC_ROOT = Path.of("F:\\SmartHome\\volt_engine\\src\\main\\java\\de\\smarthome\\volt");

    public static String scanSignatures() {
        try (var stream = Files.list(SRC_ROOT)) {
            return "PICHU & BACKUP.MD KONTEXT:\n" + VoltHygieneGuard.readPichuContext() + "\n\nJAVA-KLASSEN:\n" + stream.filter(p -> p.toString().endsWith(".java"))
                    .sorted()
                    .map(VoltProjectScanner::summarizeClass)
                    .collect(Collectors.joining("\n"));
        } catch (Exception e) {
            return "Scanner-Info: " + e.getMessage();
        }
    }

    private static String summarizeClass(Path file) {
        try {
            String lines = Files.readAllLines(file, StandardCharsets.UTF_8).stream()
                    .map(String::trim)
                    .filter(l -> l.startsWith("public class ") || l.startsWith("public record ")
                              || (l.startsWith("public ") && l.contains("(") && !l.endsWith(";")))
                    .map(l -> l.replace("{", "").trim())
                    .collect(Collectors.joining(" | "));
            return "- " + file.getFileName() + ": " + lines;
        } catch (Exception e) {
            return "- " + file.getFileName();
        }
    }
}