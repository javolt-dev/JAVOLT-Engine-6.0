package de.smarthome.volt;

import javax.swing.*;
import java.awt.*;

public class VoltSpark3DRenderer extends JPanel {
    private double angle = 0.0;

    public VoltSpark3DRenderer() {
        setPreferredSize(new Dimension(260, 400));
        setBackground(new Color(10, 14, 20));
        new Timer(35, e -> {
            angle += VoltBigChat.busy ? 0.095 : 0.028;
            repaint();
        }).start();
    }

    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        boolean b = VoltBigChat.busy;
        double pulse = b ? (1.0 + 0.14 * Math.sin(System.currentTimeMillis() / 86.0)) : 1.0;
        Color mainCol = b ? new Color(255, 220, 0) : new Color(0, 240, 255);

        g2.setColor(mainCol);
        g2.setStroke(new BasicStroke(2.0f));
        g2.drawRect(2, 2, getWidth() - 5, getHeight() - 5);
        g2.drawString(b ? "VOLT-SPARK: VOLT-BOOST" : "VOLT-SPARK: ONLINE", 22, 28);

        int cx = getWidth() / 2;
        int cy = getHeight() / 2 + 25;
        double c = Math.cos(angle), s = Math.sin(angle);

        // 3D-Kugel-Kopf & Koerper (Breiten- & Laengengrad-Ringe)
        for (int lat = -60; lat <= 60; lat += 30) {
            double r = Math.cos(Math.toRadians(lat)) * 52 * pulse;
            double y = Math.sin(Math.toRadians(lat)) * 48 * pulse;
            g2.setColor(new Color(mainCol.getRed(), mainCol.getGreen(), mainCol.getBlue(), 130));
            g2.drawOval((int)(cx - r), (int)(cy + y - r * 0.28), (int)(r * 2), (int)(r * 0.56));
        }
        for (int lon = 0; lon < 180; lon += 45) {
            double a = angle + Math.toRadians(lon);
            int rx = (int)(Math.abs(Math.cos(a)) * 52 * pulse);
            g2.drawOval(cx - rx, (int)(cy - 48 * pulse), Math.max(4, rx * 2), (int)(96 * pulse));
        }

        // Spitze Blitz-Ohren mit dunklen Spitzen
        double[][] pts = {
            {-22,-38,0}, {-46,-76,8}, {-10,-44,0},
            {22,-38,0}, {46,-76,8}, {10,-44,0},
            {-28,10,44}, {28,10,44},
            {-16,-12,48},{16,-12,48},
            {0,18,-48}, {24,-6,-66}, {10,-24,-78}, {36,-54,-96}
        };
        int[] sx = new int[pts.length], sy = new int[pts.length];
        for (int i = 0; i < pts.length; i++) {
            double x = pts[i][0] * pulse, y = pts[i][1] * pulse, z = pts[i][2] * pulse;
            double rx = x * c - z * s, rz = x * s + z * c;
            double fp = 250.0 / (250.0 + rz);
            sx[i] = cx + (int)(rx * fp);
            sy[i] = cy + (int)(y * fp);
        }

        g2.setStroke(new BasicStroke(2.5f));
        g2.setColor(new Color(255, 220, 0));
        g2.drawLine(sx[0], sy[0], sx[1], sy[1]); g2.drawLine(sx[1], sy[1], sx[2], sy[2]);
        g2.drawLine(sx[3], sy[3], sx[4], sy[4]); g2.drawLine(sx[4], sy[4], sx[5], sy[5]);
        // 3D-Zickzack-Blitz-Schweif
        g2.drawLine(sx[10], sy[10], sx[11], sy[11]);
        g2.drawLine(sx[11], sy[11], sx[12], sy[12]);
        g2.drawLine(sx[12], sy[12], sx[13], sy[13]);

        // Dunkle Ohrspitzen, leuchtende Augen & rote Energie-Wangen
        g2.setColor(Color.BLACK);
        g2.fillOval(sx[1] - 5, sy[1] - 5, 10, 10);
        g2.fillOval(sx[4] - 5, sy[4] - 5, 10, 10);

        g2.setColor(Color.WHITE);
        g2.fillOval(sx[8] - 5, sy[8] - 5, 10, 10);
        g2.fillOval(sx[9] - 5, sy[9] - 5, 10, 10);

        g2.setColor(new Color(255, 45, 75));
        g2.fillOval(sx[6] - 8, sy[6] - 8, 16, 16);
        g2.fillOval(sx[7] - 8, sy[7] - 8, 16, 16);
    }
}
