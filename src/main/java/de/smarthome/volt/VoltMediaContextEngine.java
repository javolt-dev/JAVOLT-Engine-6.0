package de.smarthome.volt;

import java.awt.*;
import java.io.*;
import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.*;

public class VoltMediaContextEngine {
    public static final int FRAME_DELAY_MS = 15; // 66 FPS
    public static final float TEMPORAL_SMOOTHING = 0.22f; // Knackiges 1:1-Nachziehen ohne Zonen-Schlieren

    public static final AtomicBoolean running = new AtomicBoolean(false);
    private static volatile float audioEnergy = 0.0f;

    private static final MethodHandle getDC, releaseDC, createCompatibleDC, deleteDC,
            createCompatibleBitmap, selectObject, deleteObject, bitBlt, getDIBits;

    static {
        Linker lk = Linker.nativeLinker();
        SymbolLookup u32 = SymbolLookup.libraryLookup("user32.dll", Arena.global());
        SymbolLookup g32 = SymbolLookup.libraryLookup("gdi32.dll", Arena.global());
        getDC = lk.downcallHandle(u32.find("GetDC").orElseThrow(), FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        releaseDC = lk.downcallHandle(u32.find("ReleaseDC").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        createCompatibleDC = lk.downcallHandle(g32.find("CreateCompatibleDC").orElseThrow(), FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        deleteDC = lk.downcallHandle(g32.find("DeleteDC").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
        createCompatibleBitmap = lk.downcallHandle(g32.find("CreateCompatibleBitmap").orElseThrow(), FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
        selectObject = lk.downcallHandle(g32.find("SelectObject").orElseThrow(), FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        deleteObject = lk.downcallHandle(g32.find("DeleteObject").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
        bitBlt = lk.downcallHandle(g32.find("BitBlt").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
        getDIBits = lk.downcallHandle(g32.find("GetDIBits").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    }

    public static void attachButton(JButton btn) {
        for (var al : btn.getActionListeners()) btn.removeActionListener(al);
        btn.addActionListener(e -> {
            toggle(VoltWledZoneMapper.DEFAULT_IP);
            boolean on = running.get();
            btn.setText(on ? "WLED: LIVE" : "WLED-SYNC");
            btn.setForeground(on ? new Color(255, 70, 190) : new Color(0, 235, 255));
            btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED, on ? new Color(255, 150, 225) : new Color(120, 250, 255), on ? new Color(110, 15, 75) : new Color(0, 80, 100)),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)));
        });
    }

    public static void toggle(String ip) {
        if (running.getAndSet(!running.get())) return;
        new Thread(VoltMediaContextEngine::audioListenerLoop, "Volt-Audio-Bridge").start();
        new Thread(() -> loop(ip), "Volt-WLED-Live").start();
    }

    private static void audioListenerLoop() {
        Process p = null;
        try {
            p = new ProcessBuilder("F:\\SmartHome\\volt_engine\\VoltAudioBridge.exe").redirectErrorStream(true).start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while (running.get() && (line = br.readLine()) != null) {
                    try { audioEnergy = Float.parseFloat(line.trim()); } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {
        } finally { if (p != null) p.destroyForcibly(); }
    }

    private static Color lerpColor(Color cur, Color target, float speed) {
        int r = (int)(cur.getRed() + (target.getRed() - cur.getRed()) * speed);
        int g = (int)(cur.getGreen() + (target.getGreen() - cur.getGreen()) * speed);
        int b = (int)(cur.getBlue() + (target.getBlue() - cur.getBlue()) * speed);
        return new Color(Math.max(0, Math.min(255, r)), Math.max(0, Math.min(255, g)), Math.max(0, Math.min(255, b)));
    }
    private static void captureGdiPixels(int w, int h, MemorySegment bmi, MemorySegment pixelBuf, Color[] tgtLeds) throws Throwable {
        MemorySegment hdcScreen = (MemorySegment) getDC.invoke(MemorySegment.NULL);
        MemorySegment hdcMem = (MemorySegment) createCompatibleDC.invoke(hdcScreen);
        MemorySegment hBmp = (MemorySegment) createCompatibleBitmap.invoke(hdcScreen, w, h);
        MemorySegment oldObj = (MemorySegment) selectObject.invoke(hdcMem, hBmp);
        bitBlt.invoke(hdcMem, 0, 0, w, h, hdcScreen, 0, 0, 0x00CC0020);
        getDIBits.invoke(hdcMem, hBmp, 0, h, pixelBuf, bmi, 0);
        selectObject.invoke(hdcMem, oldObj);
        deleteObject.invoke(hBmp);
        deleteDC.invoke(hdcMem);
        releaseDC.invoke(MemorySegment.NULL, hdcScreen);

        int padX = Math.max(16, w / 30), padY = Math.max(16, h / 30);
        for (int i = 0; i < VoltWledZoneMapper.LED_COUNT; i++) {
            int sx, sy;
            if (i < 50) {
                float t = i / 49.0f;
                sx = padX;
                sy = (int)((h - padY) - t * (h - 2 * padY));
            } else if (i < 200) {
                float t = (i - 50) / 149.0f;
                sx = (int)(padX + t * (w - 2 * padX));
                sy = padY;
            } else if (i < 250) {
                float t = (i - 200) / 49.0f;
                sx = (int)((w - padX) - t * (w - 2 * padX));
                sy = h - padY;
            } else {
                float t = (i - 250) / 49.0f;
                sx = w - padX;
                sy = (int)(padY + t * (h - 2 * padY));
            }

            // 2-Ring-3D-Tiefen-Scanner: Aeusserer Rand (70%) + Innerer Tiefenring (30%)
            int inX = sx + (w / 2 - sx) / 8;
            int inY = sy + (h / 2 - sy) / 8;
            long r = 0, g = 0, b = 0, cnt = 0;
            for (int dy = -4; dy <= 4; dy += 2) {
                for (int dx = -4; dx <= 4; dx += 2) {
                    int x1 = Math.max(0, Math.min(w - 1, sx + dx));
                    int y1 = Math.max(0, Math.min(h - 1, sy + dy));
                    int bgra1 = pixelBuf.get(ValueLayout.JAVA_INT, ((long) y1 * w + x1) * 4L);
                    int x2 = Math.max(0, Math.min(w - 1, inX + dx));
                    int y2 = Math.max(0, Math.min(h - 1, inY + dy));
                    int bgra2 = pixelBuf.get(ValueLayout.JAVA_INT, ((long) y2 * w + x2) * 4L);
                    r += ((bgra1 >> 16) & 0xFF) * 7 + ((bgra2 >> 16) & 0xFF) * 3;
                    g += ((bgra1 >> 8) & 0xFF) * 7 + ((bgra2 >> 8) & 0xFF) * 3;
                    b += (bgra1 & 0xFF) * 7 + (bgra2 & 0xFF) * 3;
                    cnt += 10;
                }
            }
            float[] hsb = Color.RGBtoHSB((int)(r / cnt), (int)(g / cnt), (int)(b / cnt), null);
            boolean isLowerOrSide = (i < 50) || (i >= 200);
            float gamma = isLowerOrSide ? 0.56f : 0.80f;
            float bri = (float) Math.pow(Math.max(0.10f, hsb[2]), gamma);
            tgtLeds[i] = Color.getHSBColor(hsb[0], Math.min(1.0f, hsb[1] * 1.30f), Math.min(1.0f, bri));
        }
    }

    private static void loop(String ip) {
        Dimension dim = Toolkit.getDefaultToolkit().getScreenSize();
        int w = dim.width, h = dim.height;

        Color[] curLeds = new Color[VoltWledZoneMapper.LED_COUNT];
        Color[] tgtLeds = new Color[VoltWledZoneMapper.LED_COUNT];
        java.util.Arrays.fill(curLeds, Color.BLACK);
        java.util.Arrays.fill(tgtLeds, Color.BLACK);

        float smoothBass = 0.25f, autoMax = 0.015f, musicConfidence = 0.25f;
        long lastCap = 0;

        try (Arena arena = Arena.ofConfined()) {
            MemorySegment bmi = arena.allocate(40);
            bmi.set(ValueLayout.JAVA_INT, 0, 40);
            bmi.set(ValueLayout.JAVA_INT, 4, w);
            bmi.set(ValueLayout.JAVA_INT, 8, -h);
            bmi.set(ValueLayout.JAVA_SHORT, 12, (short) 1);
            bmi.set(ValueLayout.JAVA_SHORT, 14, (short) 32);
            MemorySegment pixelBuf = arena.allocate((long) w * h * 4L);

            while (running.get()) {
                try {
                    long now = System.currentTimeMillis();
                    if (VoltWledZoneMapper.isAmbilightMode()) {
                        float p = audioEnergy;
                        if (p > 0.001f) {
                            if (p > autoMax) autoMax = p;
                            else autoMax = Math.max(0.008f, autoMax * 0.993f);
                        }
                        float norm = (p > 0.001f) ? Math.min(1.0f, p / autoMax) : 0.0f;
                        smoothBass = norm > smoothBass ? (smoothBass * 0.50f + norm * 0.50f) : (smoothBass * 0.85f + norm * 0.15f);

                        if (now - lastCap > FRAME_DELAY_MS) {
                            captureGdiPixels(w, h, bmi, pixelBuf, tgtLeds);
                            lastCap = now;
                        }
                        // Automatische Musik-vs.-Film-Erkennung anhand der Beat-Dichte
                        boolean isBeat = norm > 0.62f;
                        musicConfidence = isBeat
                            ? Math.min(1.0f, musicConfidence + 0.035f)
                            : Math.max(0.0f, musicConfidence - 0.006f);
                        float maxMix = 0.18f + musicConfidence * 0.64f; // 18% bei Film -> bis 82% kraeftige Farben bei Musik!

                        Color[] outLeds = new Color[VoltWledZoneMapper.LED_COUNT];
                        float musicHueBase = (float)((now * 0.000045) % 1.0);
                        float beatIntensity = Math.max(0.0f, (smoothBass - 0.18f) * 1.25f);
                        for (int i = 0; i < VoltWledZoneMapper.LED_COUNT; i++) {
                            curLeds[i] = lerpColor(curLeds[i], tgtLeds[i], TEMPORAL_SMOOTHING);
                            float dist = Math.abs(i - 125) / 175.0f;
                            float wave = (float)(0.5 + 0.5 * Math.sin(now * 0.0065 - dist * 7.0f));
                            float mix = Math.min(maxMix, beatIntensity * wave * (0.35f + musicConfidence * 0.65f));
                            Color musicCol = Color.getHSBColor((float)((musicHueBase + dist * 0.55f) % 1.0f), 1.0f, 1.0f);
                            outLeds[i] = lerpColor(curLeds[i], musicCol, mix);
                        }
                        VoltWledZoneMapper.sendPerLedArray(ip, outLeds);

                    } else if (VoltWledZoneMapper.isMusicMode()) {
                        float p = audioEnergy;
                        if (p > 0.001f) {
                            if (p > autoMax) autoMax = p;
                            else autoMax = Math.max(0.008f, autoMax * 0.993f);
                        }
                        float norm = (p > 0.001f) ? Math.min(1.0f, p / autoMax) : 0.15f;
                        smoothBass = norm > smoothBass ? (smoothBass * 0.50f + norm * 0.50f) : (smoothBass * 0.84f + norm * 0.16f);
                        VoltWledZoneMapper.sendMusicFrame(ip, smoothBass);

                    } else {
                        VoltWledZoneMapper.sendSolidColor(ip, VoltWledZoneMapper.getStaticColor());
                    }
                    Thread.sleep(FRAME_DELAY_MS);
                } catch (Throwable ignored) {}
            }
        }
    }
}