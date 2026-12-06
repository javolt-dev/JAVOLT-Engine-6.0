package de.smarthome.volt;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

public class VoltReadmeGenerator {
    private static final Path ROOT = Path.of("F:\\SmartHome\\volt_engine");

    public static String generate() {
        try {
            List<String> javaFiles = listByExt(ROOT.resolve("src"), ".java");
            List<String> cFiles = listByExt(ROOT.resolve("native"), ".c");
            List<String> shaders = listByExt(ROOT.resolve("shaders"), ".comp");
            List<String> scripts = listByExt(ROOT.resolve("scripts"), ".lua");

            StringBuilder md = new StringBuilder();
            md.append("# VOLT-ENGINE & VOLT-STUDIO (Autarkes Wohnzimmer-Cluster)\n\n");
            md.append("Stand: ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"))).append("\n\n");
            md.append("## Hardware & Nodes\n");
            md.append("- Haupt-Node (Pikachu / Windows): AMD Ryzen 5 9600X (Zen 5 AVX-512) + AMD Radeon RX 9060 XT 16 GB VRAM (RDNA 4 Vulkan 1.4)\n");
            md.append("- Couch-Node (Pichu / Debian): Always-On Display, Low-Latency UDP Bridge & SmartHome-Steuerung\n\n");
            md.append("## Engine-Inventar\n");
            md.append("- Java 25 Klassen: ").append(javaFiles.size()).append("\n");
            md.append("- C23 Native Module: ").append(cFiles.size()).append("\n");
            md.append("- GLSL Vulkan Shader: ").append(shaders.size()).append("\n");
            md.append("- Lua Automationen: ").append(scripts.size()).append("\n\n");
            md.append("## Java 25 Module\n");
            for (String f : javaFiles) md.append("- ").append(f).append("\n");
            if (!cFiles.isEmpty()) {
                md.append("\n## C23 Native Module\n");
                for (String f : cFiles) md.append("- ").append(f).append("\n");
            }
            Files.writeString(ROOT.resolve("README.md"), md.toString(), StandardCharsets.UTF_8);
            return "README.md aktualisiert (" + javaFiles.size() + " Java, " + cFiles.size() + " C23)";
        } catch (Exception e) {
            return "README_ERROR: " + e.getMessage();
        }
    }

    private static List<String> listByExt(Path dir, String ext) {
        if (!Files.exists(dir)) return List.of();
        try (var stream = Files.walk(dir)) {
            return stream.filter(p -> p.toString().endsWith(ext))
                         .map(p -> p.getFileName().toString())
                         .sorted()
                         .collect(Collectors.toList());
        } catch (Exception e) {
            return List.of();
        }
    }

    public static void main(String[] args) {
        System.out.println(generate());
    }
}
