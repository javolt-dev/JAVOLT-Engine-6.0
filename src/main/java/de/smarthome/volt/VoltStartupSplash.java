package de.smarthome.volt;

import javax.sound.sampled.*;
import javax.swing.*;
import java.awt.*;

public class VoltStartupSplash {
    public static void showAndPlay() {
        new Thread(() -> {
            try {
                AudioFormat fmt = new AudioFormat(44100f, 16, 1, true, false);
                SourceDataLine line = AudioSystem.getSourceDataLine(fmt);
                line.open(fmt); line.start();
                byte[] buf = new byte[44100 * 2];
                for (int i = 0; i < 44100; i++) {
                    double t = i / 44100.0;
                    double env = Math.sin(Math.min(1.0, t * 6.0) * Math.PI / 2.0) * Math.exp(-t * 6.0);
                    double s = 0.50 * Math.sin(2 * Math.PI * 66.0 * t) + 0.30 * Math.sin(2 * Math.PI * 220.0 * t) + 0.20 * Math.sin(2 * Math.PI * (330.0 + t * 280.0) * t);
                    short v = (short) (Math.max(-1.0, Math.min(1.0, s * env)) * 18000);
                    buf[i * 2] = (byte) (v & 0xff); buf[i * 2 + 1] = (byte) ((v >> 8) & 0xff);
                }
                line.write(buf, 0, buf.length); line.drain(); line.close();
            } catch (Throwable ignored) {}
        }).start();

        JWindow w = new JWindow();
        w.setSize(560, 260); w.setLocationRelativeTo(null); w.setAlwaysOnTop(true);
        w.add(new JPanel() {
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(10, 14, 28)); g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(0, 240, 255)); g2.drawRect(2, 2, getWidth() - 5, getHeight() - 5);
                g2.setColor(new Color(255, 210, 40));
                g2.fillPolygon(new int[]{285, 255, 280, 265, 305, 280}, new int[]{24, 82, 82, 134, 72, 72}, 6);
                g2.setFont(new Font("Consolas", Font.BOLD, 34));
                g2.drawString("JAVOLT ENGINE 6.0", 145, 178);
                g2.setColor(new Color(0, 240, 255)); g2.setFont(new Font("Consolas", Font.BOLD, 14));
                g2.drawString("RX-9060-XT // ZEN-5 // UNIFIED STUDIO ONLINE", 102, 212);
            }
        });
        w.setVisible(true);
        new Timer(1700, e -> w.dispose()).start();
    }
}