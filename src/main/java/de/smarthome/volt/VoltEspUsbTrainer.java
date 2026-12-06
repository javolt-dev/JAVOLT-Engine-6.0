package de.smarthome.volt;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class VoltEspUsbTrainer {
    public static final Path FIRMWARE_DIR = Paths.get("F:\\SmartHome\\volt_engine\\esp32_firmware");
    public static final String BOARD_FQBN = "esp32:esp32:esp32"; // ESP32-WROOM-32

    // Erkennt automatisch den USB-COM-Port des angeschlossenen ESP32-WROOM-32
    public static String detectEsp32Port() {
        try {
            Process p = new ProcessBuilder("powershell", "-NoProfile", "-Command",
                "Get-CimInstance Win32_SerialPort | ForEach-Object { $_.DeviceID + '|' + $_.Description }")
                .redirectErrorStream(true).start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                String fallback = null;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.startsWith("COM")) {
                        String[] parts = line.split("\\|", 2);
                        String port = parts[0].trim();
                        String desc = parts.length > 1 ? parts[1].toLowerCase() : "";
                        if (desc.contains("cp210") || desc.contains("ch340") || desc.contains("uart") || desc.contains("usb")) {
                            return port;
                        }
                        if (fallback == null) fallback = port;
                    }
                }
                return fallback != null ? fallback : "KEIN_COM_PORT";
            }
        } catch (Throwable t) {
            return "FEHLER: " + t.getMessage();
        }
    }

    // Erstellt die eigene autarke ESP32-WROOM-32 Firmware-Vorlage (USB-Serial Turbo + Offline-Licht)
    public static String prepareStarterSketch(int dataPin) {
        try {
            Path sketchDir = FIRMWARE_DIR.resolve("javolt_wroom32_node");
            Files.createDirectories(sketchDir);
            String code =
                "// JAVOLT OS 6.0 - Autarke ESP32-WROOM-32 Licht-Node Firmware\n" +
                "// 300x WS2812B | USB-Serial Highspeed (2.000.000 Baud) + Offline-Ambient\n" +
                "#include <FastLED.h>\n" +
                "#define NUM_LEDS 300\n" +
                "#define DATA_PIN " + dataPin + "\n" +
                "CRGB leds[NUM_LEDS];\n" +
                "unsigned long lastUsbFrame = 0;\n\n" +
                "void setup() {\n" +
                " Serial.begin(2000000);\n" +
                " FastLED.addLeds<WS2812B, DATA_PIN, GRB>(leds, NUM_LEDS);\n" +
                " FastLED.setBrightness(220);\n" +
                "}\n\n" +
                "void loop() {\n" +
                " // Adalight-Header ('Ada') fuer verlustfreies 120-FPS USB-Ambilight\n" +
                " if (Serial.available() >= 6) {\n" +
                " if (Serial.read() == 'A' && Serial.read() == 'd' && Serial.read() == 'a') {\n" +
                " uint8_t hi = Serial.read(), lo = Serial.read(), chk = Serial.read();\n" +
                " if (chk == (hi ^ lo ^ 0x55)) {\n" +
                " int count = min(NUM_LEDS, ((hi << 8) | lo) + 1);\n" +
                " Serial.readBytes((char*)leds, count * 3);\n" +
                " FastLED.show();\n" +
                " lastUsbFrame = millis();\n" +
                " }\n" +
                " }\n" +
                " }\n" +
                " // Offline-Modus (wenn PC aus): Sanftes autarkes Raumlicht\n" +
                " if (millis() - lastUsbFrame > 3000) {\n" +
                " uint8_t beat = beatsin8(12, 40, 140);\n" +
                " fill_solid(leds, NUM_LEDS, CHSV(190, 220, beat));\n" +
                " FastLED.show();\n" +
                " delay(20);\n" +
                " }\n" +
                "}\n";
            Path ino = sketchDir.resolve("javolt_wroom32_node.ino");
            Files.writeString(ino, code, StandardCharsets.UTF_8);
            return "SKETCH BEREIT: " + ino + " (USB-Port: " + detectEsp32Port() + ")";
        } catch (Throwable t) {
            return "SKETCH FEHLER: " + t.getMessage();
        }
    }

    // Kompiliert & flasht den ESP32-WROOM-32 vollautomatisch per USB (ohne BOOT-Knopf via DTR/RTS!)
    public static String flashWroom32OverUsb() {
        String port = detectEsp32Port();
        if (!port.startsWith("COM")) return "ABBRUCH: Kein ESP32-WROOM-32 an USB gefunden (" + port + ").";
        Path sketchDir = FIRMWARE_DIR.resolve("javolt_wroom32_node");
        if (!Files.exists(sketchDir)) prepareStarterSketch(2); // Standard WLED Data-Pin GPIO 2
        try {
            Process p = new ProcessBuilder("arduino-cli", "compile", "--upload",
                "-p", port, "--fqbn", BOARD_FQBN, sketchDir.toString())
                .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int exit = p.waitFor();
            return exit == 0 ? "FLASH OK auf " + port + "!" : "FLASH HINWEIS (" + port + "): " + out;
        } catch (Throwable t) {
            return "ARDUINO-CLI FEHLT NOCH: " + t.getMessage();
        }
    }
}