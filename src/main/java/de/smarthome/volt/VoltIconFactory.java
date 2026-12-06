package de.smarthome.volt;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.*;

public class VoltIconFactory {
    public static BufferedImage createIcon(int s) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(new Color(10, 14, 30));
        g2.fillRoundRect(2, 2, s - 4, s - 4, s / 4, s / 4);
        g2.setStroke(new BasicStroke(Math.max(2f, s / 20f)));
        g2.setColor(new Color(0, 240, 255));
        g2.drawRoundRect(3, 3, s - 6, s - 6, s / 4, s / 4);
        g2.setColor(new Color(255, 210, 40));
        int[] bx = {(int)(s*0.56), (int)(s*0.28), (int)(s*0.50), (int)(s*0.40), (int)(s*0.72), (int)(s*0.50)};
        int[] by = {(int)(s*0.12), (int)(s*0.54), (int)(s*0.54), (int)(s*0.88), (int)(s*0.44), (int)(s*0.44)};
        g2.fillPolygon(bx, by, 6);
        g2.dispose();
        return img;
    }

    public static void main(String[] args) throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(createIcon(64), "png", png);
        byte[] data = png.toByteArray();
        ByteBuffer hdr = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN);
        hdr.putShort((short) 0).putShort((short) 1).putShort((short) 1);
        hdr.put((byte) 64).put((byte) 64).put((byte) 0).put((byte) 0);
        hdr.putShort((short) 1).putShort((short) 32).putInt(data.length).putInt(22);
        try (OutputStream os = Files.newOutputStream(Path.of("F:\\SmartHome\\volt_engine\\voltforge.ico"))) {
            os.write(hdr.array()); os.write(data);
        }
    }
}