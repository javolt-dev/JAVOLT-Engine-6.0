package de.smarthome.volt;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import javax.swing.*;

public class VoltJarvisHeartbeat {
    private static volatile boolean started = false;
    private static volatile boolean voiceEnabled = true;
    public static volatile String lastTemp = "--";
    public static volatile String lastHum = "--";

    public static void speakAsync(String text) {
        if (!voiceEnabled || text == null || text.isBlank()) return;
        new Thread(() -> {
            try {
                String clean = text.replace("\"", "").replace("'", "").replace("\n", " ");
                String ps = "Add-Type -AssemblyName System.Speech; $s = New-Object System.Speech.Synthesis.SpeechSynthesizer; $s.Rate = 1; $s.Speak('" + clean + "')";
                new ProcessBuilder("powershell", "-NoProfile", "-Command", ps).start();
            } catch (Throwable ignored) {}
        }, "JOS-Voice").start();
    }

    public static void startHeartbeat(JTextArea out) {
        if (started) return;
        started = true;

        new Thread(() -> {
            try (DatagramSocket ds = new DatagramSocket(9876)) {
                byte[] buf = new byte[2048];
                while (true) {
                    DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                    ds.receive(pkt);
                    String cmd = new String(pkt.getData(), 0, pkt.getLength(), StandardCharsets.UTF_8).trim();
                    if (cmd.startsWith("THERMO:")) {
                        String[] parts = cmd.substring(7).split("\\|");
                        if (parts.length >= 2) { lastTemp = parts[0].trim(); lastHum = parts[1].trim(); }
                    } else if (!cmd.isEmpty()) {
                        SwingUtilities.invokeLater(() -> {
                            out.append("\n[PICHU -> PIKACHU]: " + cmd + "\n");
                            String instant = handleInstantCommand(cmd, out);
                            if (instant != null) {
                                out.append("JOS: " + instant + "\n");
                                try {
                                    byte[] rb = instant.getBytes(StandardCharsets.UTF_8);
                                    ds.send(new DatagramPacket(rb, rb.length, InetAddress.getByName("192.168.178.31"), 9877));
                                } catch (Throwable ignored) {}
                            }
                        });
                    }
                }
            } catch (Throwable ignored) {}
        }, "JOS-Pichu-UDP").start();

        new Thread(() -> {
            try {
                Thread.sleep(1500);
                int hour = LocalTime.now().getHour();
                String greet = (hour < 12) ? "Guten Morgen" : (hour < 18) ? "Guten Tag" : "Guten Abend";
                String bootMsg = greet + ". JOS 6.0 ist online und hoert auf Sidekick Pichu.";
                SwingUtilities.invokeLater(() -> out.append("\n[JOS LIVE-KERN] " + bootMsg + "\n"));
                speakAsync(bootMsg);
            } catch (Throwable ignored) {}
        }, "JOS-Heartbeat").start();
    }

    public static String handleInstantCommand(String input, JTextArea out) {
        String low = input.trim().toLowerCase();
        if (low.contains("pichu online") || low.contains("pichu ping")) {
            speakAsync("Sidekick Pichu ist verbunden.");
            return "Sidekick Pichu ist verbunden und bereit.";
        }
        if (low.contains("temperatur") || low.contains("klima") || low.contains("wie warm")) {
            String msg = "Aktuell sind es " + lastTemp + " Grad Celsius bei " + lastHum + " Prozent Luftfeuchtigkeit.";
            speakAsync(msg);
            return msg;
        }
        if (low.contains("status")) {
            String msg = "Alle Systeme auf Pikachu laufen stabil. Licht-Engine und UDP-Funk sind aktiv.";
            speakAsync(msg);
            return msg;
        }
        return null;
    }
}