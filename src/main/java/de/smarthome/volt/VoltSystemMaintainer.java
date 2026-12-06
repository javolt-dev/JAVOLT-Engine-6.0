package de.smarthome.volt;

import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javax.swing.*;

public class VoltSystemMaintainer {
    public static final Path SRC_DIR = Paths.get("F:\\SmartHome\\volt_engine\\src\\main\\java\\de\\smarthome\\volt");
    public static final Path SNAPSHOT_DIR = Paths.get("F:\\SmartHome\\volt_engine\\.safe_snapshots");
    public static volatile boolean safeBrainstormMode = true;

    public static final String MAINTAINER_SYSTEM_PROMPT =
        "Du bist J.A.R.V.I.S. SYSTEM-MAINTAINER & ARCHITEKT von JAVOLT OS 6.0. " +
        "Deine oberste Regel: Sicherheit, Stabilitaet und Idiotensicherheit fuer den Nutzer. " +
        "1. Im normalen Gespraech bist du ein klarer, strukturierter Brainstormer und Berater ? veraendere niemals ungefragt bestehenden Code. " +
        "2. Wenn eine Code-Aenderung gewuenscht ist, plane zuerst knapp die Schritte und nutze nur minimale, chirurgische Eingriffe statt kompletter Datei-Neuschreibungen. " +
        "3. Erklaere komplexe Technik in einfachen, direkten Saetzen. " +
        "4. HARDWARE-WISSEN (ESP32-WROOM-32): Am PC haengt ein ESP32-WROOM-32 (300x WS2812B) direkt per USB 3.0 am USB-C-Port. " +
        "Ueber die Klasse VoltEspUsbTrainer (detectEsp32Port, prepareStarterSketch, flashWroom32OverUsb) wird der Chip vollautomatisch per DTR/RTS ohne BOOT-Knopf programmiert (Adalight USB-Serial 2.000.000 Baud + autarkes Offline-Licht).";

    // Zieht automatisch vor jedem Eingriff einen versteckten Snapshot der Datei
    public static synchronized Path createSnapshot(String fileName) {
        try {
            Files.createDirectories(SNAPSHOT_DIR);
            Path target = SRC_DIR.resolve(fileName);
            if (!Files.exists(target)) return null;
            String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS"));
            Path snap = SNAPSHOT_DIR.resolve(ts + "__" + fileName + ".bak");
            Files.copy(target, snap, StandardCopyOption.REPLACE_EXISTING);
            return snap;
        } catch (Throwable ignored) {
            return null;
        }
    }

    // Stellt den letzten Snapshot mit 1 Klick wieder her (Rollback-Notbremse)
    public static synchronized String rollbackLastSnapshot() {
        try {
            if (!Files.exists(SNAPSHOT_DIR)) return "ROLLBACK: Noch keine Snapshots vorhanden.";
            Optional<Path> latest = Files.list(SNAPSHOT_DIR)
                .filter(p -> p.toString().endsWith(".bak"))
                .max(Comparator.comparing(p -> p.getFileName().toString()));
            if (latest.isEmpty()) return "ROLLBACK: Kein Snapshot gefunden.";
            Path snap = latest.get();
            String name = snap.getFileName().toString();
            String origName = name.substring(name.indexOf("__") + 2, name.length() - 4);
            Path dest = SRC_DIR.resolve(origName);
            Files.copy(snap, dest, StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(snap);
            return "ROLLBACK OK: " + origName + " sicher wiederhergestellt!";
        } catch (Throwable t) {
            return "ROLLBACK FEHLER: " + t.getMessage();
        }
    }

    // Wende chirurgischen Patch sicher an (Snapshot -> Patch -> javac-Test -> bei Fehler Auto-Rollback!)
    public static synchronized String applySafePatch(String fileName, String searchBlock, String replaceBlock) {
        Path target = SRC_DIR.resolve(fileName);
        if (!Files.exists(target)) return "FEHLER: Datei " + fileName + " nicht gefunden.";
        Path snap = createSnapshot(fileName);
        try {
            String content = Files.readString(target, StandardCharsets.UTF_8);
            if (!content.contains(searchBlock)) {
                return "ABBRUCH: Zielstelle nicht exakt gefunden ? Originaldatei blieb unberuehrt.";
            }
            String patched = content.replace(searchBlock, replaceBlock);
            Files.writeString(target, patched, StandardCharsets.UTF_8);

            // Sandbox-Compile-Check mit javac
            Process p = new ProcessBuilder("javac", "--enable-preview", "--release", "25",
                "-d", "F:\\SmartHome\\volt_engine\\target\\classes",
                "-cp", "F:\\SmartHome\\volt_engine\\target\\classes",
                target.toString())
                .redirectErrorStream(true).start();
            int exit = p.waitFor();
            if (exit != 0) {
                if (snap != null) Files.copy(snap, target, StandardCopyOption.REPLACE_EXISTING);
                return "AUTO-ROLLBACK: Patch hatte Compile-Fehler ? Originalzustand sofort wiederhergestellt!";
            }
            return "SAFE-PATCH OK: " + fileName + " geprueft & live uebernommen (Snapshot gesichert).";
        } catch (Throwable t) {
            try { if (snap != null) Files.copy(snap, target, StandardCopyOption.REPLACE_EXISTING); } catch (Throwable ignored) {}
            return "AUTO-ROLLBACK: " + t.getMessage();
        }
    }

    // Erzeugt den roten Studio-Notbremse-Button (UNDO / ROLLBACK) fuer VoltBigChat
    public static JButton createRollbackButton(JTextArea chatOut) {
        JButton btn = new JButton("UNDO / ROLLBACK");
        btn.setOpaque(true);
        btn.setFont(new Font("Consolas", Font.BOLD, 12));
        btn.setBackground(new Color(42, 16, 24));
        btn.setForeground(new Color(255, 95, 110));
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED, new Color(255, 165, 175), new Color(115, 20, 30)),
            BorderFactory.createEmptyBorder(4, 10, 4, 10)));
        btn.addActionListener(e -> {
            String res = rollbackLastSnapshot();
            btn.setText(res.startsWith("ROLLBACK OK") ? "ROLLBACK OK!" : "UNDO / ROLLBACK");
        });
        return btn;
    }
}