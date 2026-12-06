package de.smarthome.volt.simd;

import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.ByteOrder;

public class Zen5Avx512Benchmark {
    private static final VectorSpecies<Float> SPECIES = FloatVector.SPECIES_PREFERRED;

    public static void main(String[] args) {
        System.out.println("=== VOLT-ENGINE ZEN 5 AVX-512 CHECK ===");
        System.out.println("Vector-Breite: " + SPECIES.vectorBitSize() + " Bit (" + SPECIES.length() + " Floats/Zyklus)");

        int size = 4096;
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment a = arena.allocate((long) size * Float.BYTES, 64);
            MemorySegment b = arena.allocate((long) size * Float.BYTES, 64);
            for (int i = 0; i < size; i++) {
                a.setAtIndex(ValueLayout.JAVA_FLOAT, i, 0.01f * (i % 10));
                b.setAtIndex(ValueLayout.JAVA_FLOAT, i, 0.5f);
            }

            float res = 0f;
            for (int w = 0; w < 50_000; w++) res += dot(a, b, size);

            int iters = 1_000_000;
            long start = System.nanoTime();
            for (int i = 0; i < iters; i++) res += dot(a, b, size);
            long ns = System.nanoTime() - start;

            System.out.printf("Anti-DCE: %.2f | Zeit (1M x 4096d): %.2f ms | Single-Core: %.2f GFLOPS%n",
                    res, ns / 1_000_000.0, ((double) iters * size * 2) / ns);
        }
    }

    public static float dot(MemorySegment a, MemorySegment b, int len) {
        FloatVector acc = FloatVector.zero(SPECIES);
        int i = 0, bound = SPECIES.loopBound(len);
        for (; i < bound; i += SPECIES.length()) {
            long off = (long) i * Float.BYTES;
            acc = FloatVector.fromMemorySegment(SPECIES, a, off, ByteOrder.LITTLE_ENDIAN)
                    .fma(FloatVector.fromMemorySegment(SPECIES, b, off, ByteOrder.LITTLE_ENDIAN), acc);
        }
        float sum = acc.reduceLanes(VectorOperators.ADD);
        for (; i < len; i++) sum += a.getAtIndex(ValueLayout.JAVA_FLOAT, i) * b.getAtIndex(ValueLayout.JAVA_FLOAT, i);
        return sum;
    }
}
