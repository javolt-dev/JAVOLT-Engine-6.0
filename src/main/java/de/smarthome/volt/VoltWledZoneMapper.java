package de.smarthome.volt;

import java.awt.Color;
import java.net.*;

public class VoltWledZoneMapper {
    public static final String DEFAULT_IP = "192.168.178.25";
    public static final int WLED_PORT = 21324;
    public static final int LED_COUNT = 300;

    // WS2812B Hardware-Farbabgleich
    public static final float RED_GAIN = 1.00f;
    public static final float GREEN_GAIN = 0.76f;
    public static final float BLUE_GAIN = 0.70f;
    public static final double GAMMA = 2.15;

        public static volatile boolean mythicalStrobo = false;
        public static volatile float liveMasterBri = 1.0f;
    public static volatile float liveSatBoost = 1.0f;
    public static volatile float liveHueShift = 0.0f;
    public static volatile float liveBassGain = 1.0f;
    public static volatile boolean liveCustomSolid = false;
    public static volatile Color livePickedColor = new Color(180, 0, 255);
 public static volatile float liveSmooth = 0.045f; // 0.01 (ultra-weich) bis 0.35 (knackig)
    public static volatile float livePurpleBoost = 0.78f; // Lila-Schwerpunkt im Cyber-Spot
    public static volatile float liveBlueDim = 0.75f; // Blau-Daempfung (0.20 = stark gedaempft, 1.0 = voll)
    public static volatile float liveCenterBass = 1.35f; // Roter Bass-Puls in der Mitte (0.0 = aus, 2.0 = stark)
    public static volatile float liveSpectrumSpeed = 1.0f; // Farb-Fluss in der Auto-Show
 public static volatile int paletteIndex = 0;
    private static volatile int stageScene = 0;
    private static volatile long lastSceneSwitch = 0;
    private static volatile float wavePhase = 0.0f;
    private static volatile float spotPhase = 0.0f;
    private static final float[] ledTrail = new float[LED_COUNT];
 private static final float[] ledHue = new float[LED_COUNT];

    private static final String[] PALETTES = {
        "AMBILIGHT 3D+BASS",
        "BUEHNE: AUTO-SHOW",
        "BUEHNE: CYBER-SPOT",
        "FARBE: ROT",
        "FARBE: CYAN",
        "FARBE: LILA",
        "FARBE: GRUEN",
        "FARBE: GOLD",
        "FARBE: WEISS"
    };

    public static String nextPalette() {
        paletteIndex = (paletteIndex + 1) % PALETTES.length;
        return PALETTES[paletteIndex];
    }

    public static boolean isAmbilightMode() { return paletteIndex == 0; }
    public static boolean isMusicMode() { return paletteIndex == 1 || paletteIndex == 2; }

    public static Color calibrateWs2812b(Color raw) {
        double rNorm = Math.pow(raw.getRed() / 255.0, GAMMA) * RED_GAIN;
        double gNorm = Math.pow(raw.getGreen() / 255.0, GAMMA) * GREEN_GAIN;
        double bNorm = Math.pow(raw.getBlue() / 255.0, GAMMA) * BLUE_GAIN;
        return new Color(
            Math.max(0, Math.min(255, (int) Math.round(rNorm * 255.0))),
            Math.max(0, Math.min(255, (int) Math.round(gNorm * 255.0))),
            Math.max(0, Math.min(255, (int) Math.round(bNorm * 255.0)))
        );
    }

    public static Color getStaticColor() {
        return switch (paletteIndex) {
            case 3 -> new Color(255, 0, 0);
            case 4 -> new Color(0, 235, 255);
            case 5 -> new Color(185, 0, 255);
            case 6 -> new Color(0, 255, 45);
            case 7 -> new Color(255, 165, 10);
            default -> new Color(255, 240, 215);
        };
    }

    public static void sendPerLedArray(String ip, Color[] leds) {
        try (DatagramSocket sock = new DatagramSocket()) {
            byte[] buf = new byte[2 + LED_COUNT * 3];
            buf[0] = 2; buf[1] = 4;
            int max = Math.min(LED_COUNT, leds.length);
            for (int i = 0; i < max; i++) {
                Color c = calibrateWs2812b(leds[i]);
                int off = 2 + i * 3;
                buf[off] = (byte) c.getRed();
                buf[off + 1] = (byte) c.getGreen();
                buf[off + 2] = (byte) c.getBlue();
            }
            sock.send(new DatagramPacket(buf, buf.length, InetAddress.getByName(ip), WLED_PORT));
        } catch (Throwable ignored) {}
    }

    // 300-LED Buehnenbild-Lightshow (sanfte Verlaeufe + Moving-Head-Spots + 6 Szenen)
    private static Color scaleColor(Color c, float bri) { return new Color(Math.min(255, (int)(c.getRed() * bri)), Math.min(255, (int)(c.getGreen() * bri)), Math.min(255, (int)(c.getBlue() * bri))); } public static void sendMusicFrame(String ip, float rawBass) {
 if (liveCustomSolid) { sendSolidColor(ip, scaleColor(livePickedColor, liveMasterBri)); return; }
 float bass = Math.min(1.5f, rawBass * liveBassGain);
        long now = System.currentTimeMillis();
        if (paletteIndex == 1 && bass > 0.83f && (now - lastSceneSwitch > 5500)) {
            stageScene = (stageScene + 1) % 6;
            lastSceneSwitch = now;
        }
        wavePhase += 0.045f + bass * 0.22f;
        spotPhase += (0.025f + bass * 0.09f) * liveSpectrumSpeed;

        // Zwei entgegengesetzt gleitende Buehnen-Lichtkegel (Moving-Heads)
        float spot1 = (float)(150.0 + 135.0 * Math.sin(spotPhase));
        float spot2 = (float)(150.0 - 135.0 * Math.sin(spotPhase * 0.78f));

        Color[] leds = new Color[LED_COUNT];
        int scene = (paletteIndex == 2) ? 0 : stageScene;

        for (int i = 0; i < LED_COUNT; i++) {
            float pos = i / (float) LED_COUNT;
            float distCenter = Math.abs(i - 125) / 175.0f;

            // Weiche harmonische Ueberlagerung fuer stufenlose Buehnen-Verlaeufe
            float w1 = (float)(0.5 + 0.5 * Math.sin(wavePhase - distCenter * 7.5f));
            float w2 = (float)(0.5 + 0.5 * Math.cos(wavePhase * 0.6f + pos * 12.56f));
            float blend = w1 * 0.65f + w2 * 0.35f;

            // Sanfter Lichtkegel-Glanz der beiden Moving-Heads
            float d1 = Math.abs(i - spot1);
            float d2 = Math.abs(i - spot2);
            float spotGlow = (float)(Math.exp(-(d1 * d1) / 480.0) + Math.exp(-(d2 * d2) / 480.0)) * (0.35f + 0.65f * bass);

            float targetBri = Math.max(0.14f, Math.min(1.0f, (0.25f + bass * 0.75f) * (0.45f + 0.55f * blend) + spotGlow * 0.45f));
            // Seidenweiches Per-LED-Nachgluehen (Trail)
            float atk = mythicalStrobo ? 0.55f : 0.18f; float rel = mythicalStrobo ? 0.12f : 0.07f; ledTrail[i] = targetBri > ledTrail[i] ? (ledTrail[i] * (1f - atk) + targetBri * atk) : (ledTrail[i] * (1f - rel) + targetBri * rel);

            float hue = switch (scene) {
                case 0 -> (livePurpleBoost - 0.14f) + blend * 0.22f;
                case 1 -> 0.84f + blend * 0.24f; // Concert-Stage (Violett -> Rot -> Gold)
                case 2 -> 0.48f + blend * 0.26f; // Deep-Ocean / Aurora (Tiefblau -> Smaragd)
                case 3 -> 0.96f + blend * 0.16f; // Sunset-Arena (Rubinrot -> Warm-Orange)
                case 4 -> 0.33f + blend * 0.42f; // Emerald-Laser (Smaragd -> Royal-Violett)
                default -> (float)((pos * 0.85f + wavePhase * 0.025f) % 1.0f); // Full-Spectrum Stage-Gradient
            };
            if (hue > 1.0f) hue -= 1.0f;

            // Im Kern der Moving-Heads leicht pastellig-helles Buehnenlicht, aussen 100% satt
            float sat = Math.max(0.68f, 1.0f - spotGlow * 0.28f);
            float diff = hue - ledHue[i]; if (diff > 0.5f) diff -= 1.0f; if (diff < -0.5f) diff += 1.0f; ledHue[i] = mythicalStrobo ? hue : (ledHue[i] + diff * liveSmooth + 1.0f) % 1.0f; float finalHue = (ledHue[i] + liveHueShift) % 1.0f; float finalSat = Math.min(1.0f, sat * liveSatBoost); float finalBri = Math.min(1.0f, ledTrail[i] * liveMasterBri); leds[i] = Color.getHSBColor(finalHue, finalSat, finalBri);
        }
        sendPerLedArray(ip, leds);
    }

    public static void sendSolidColor(String ip, Color c) {
        Color[] leds = new Color[LED_COUNT];
        java.util.Arrays.fill(leds, c);
        sendPerLedArray(ip, leds);
    }

    public static void testPulse(String ip) { VoltMediaContextEngine.toggle(ip); }
}