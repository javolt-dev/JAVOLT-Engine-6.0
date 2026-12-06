package de.smarthome.volt;

import jdk.incubator.vector.*;
import java.lang.foreign.*;
import java.nio.ByteOrder;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.IntStream;

public class Q4KZen5Kernel {
    public static final int QK_K = 256;
    public static final int BLOCK_BYTES = 144;
    private static final VectorSpecies<Float> SPECIES = FloatVector.SPECIES_512;
    private static final ValueLayout.OfShort LE_SHORT = ValueLayout.JAVA_SHORT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);

    public static void runQ4KBenchmark() {}

    public static void matVecQ4K(ForkJoinPool pool, MemorySegment w, float[] x, float[] out, int rows, int cols) throws Exception {
        int blocksPerRow = cols / QK_K;
        long rowBytes = (long) blocksPerRow * BLOCK_BYTES;

        pool.submit(() -> IntStream.range(0, rows).parallel().forEach(r -> {
            long rowOff = r * rowBytes;
            float rowSum = 0.0f;
            float[] tmp = new float[32];

            for (int b = 0; b < blocksPerRow; b++) {
                long bOff = rowOff + (long) b * BLOCK_BYTES;
                float d = Float.float16ToFloat(w.get(LE_SHORT, bOff));
                float dmin = Float.float16ToFloat(w.get(LE_SHORT, bOff + 2));
                int xBase = b * QK_K;
                long qOff = bOff + 16;

                for (int g = 0; g < 4; g++) {
                    int sb0 = g * 2;
                    int sb1 = g * 2 + 1;
                    int sc0 = getScaleK4(w, bOff + 4, sb0);
                    int mn0 = getMinK4(w, bOff + 4, sb0);
                    int sc1 = getScaleK4(w, bOff + 4, sb1);
                    int mn1 = getMinK4(w, bOff + 4, sb1);

                    float d0 = d * sc0, m0 = dmin * mn0;
                    float d1 = d * sc1, m1 = dmin * mn1;

                    for (int i = 0; i < 32; i++) {
                        int q = w.get(ValueLayout.JAVA_BYTE, qOff + g * 32 + i) & 0xFF;
                        tmp[i] = (q & 0x0F) * d0 - m0;
                    }
                    rowSum += dot32Avx512(tmp, x, xBase + g * 64);

                    for (int i = 0; i < 32; i++) {
                        int q = w.get(ValueLayout.JAVA_BYTE, qOff + g * 32 + i) & 0xFF;
                        tmp[i] = (q >>> 4) * d1 - m1;
                    }
                    rowSum += dot32Avx512(tmp, x, xBase + g * 64 + 32);
                }
            }
            out[r] = rowSum;
        })).get();
    }

    private static int getScaleK4(MemorySegment w, long scOff, int j) {
        if (j < 4) return w.get(ValueLayout.JAVA_BYTE, scOff + j) & 63;
        int b8 = w.get(ValueLayout.JAVA_BYTE, scOff + j + 4) & 0xFF;
        int b0 = w.get(ValueLayout.JAVA_BYTE, scOff + j - 4) & 0xFF;
        return (b8 & 0x0F) | ((b0 >>> 6) << 4);
    }

    private static int getMinK4(MemorySegment w, long scOff, int j) {
        if (j < 4) return w.get(ValueLayout.JAVA_BYTE, scOff + j + 4) & 63;
        int b8 = w.get(ValueLayout.JAVA_BYTE, scOff + j + 4) & 0xFF;
        int b4 = w.get(ValueLayout.JAVA_BYTE, scOff + j) & 0xFF;
        return (b8 >>> 4) | ((b4 >>> 6) << 4);
    }

    private static float dot32Avx512(float[] a, float[] b, int bOffset) {
        FloatVector v0 = FloatVector.fromArray(SPECIES, a, 0).mul(FloatVector.fromArray(SPECIES, b, bOffset));
        FloatVector v1 = FloatVector.fromArray(SPECIES, a, 16).fma(FloatVector.fromArray(SPECIES, b, bOffset + 16), v0);
        return v1.reduceLanes(VectorOperators.ADD);
    }
}
