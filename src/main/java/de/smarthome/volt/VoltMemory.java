package de.smarthome.volt;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class VoltMemory {
    private static final Path MEM_FILE = Path.of("F:\\SmartHome\\volt_engine\\config\\lessons_learned.txt");

    public static String readRules() {
        try {
            return Files.exists(MEM_FILE) ? Files.readString(MEM_FILE, StandardCharsets.UTF_8).replace("\uFEFF", "") : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static void learn(String lesson) {
        try {
            String stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
            String line = "- [" + stamp + "] " + lesson.replace("\n", " ").trim() + "\n";
            Files.writeString(MEM_FILE, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {}
    }
}
