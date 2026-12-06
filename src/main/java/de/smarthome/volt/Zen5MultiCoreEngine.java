package de.smarthome.volt;

import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.IntStream;

public class Zen5MultiCoreEngine {
    private static final VectorSpecies<Float> SPECIES = FloatVector.SPECIES_512;

    public static void runBenchmark() throws Exception {
        int rows = 4096;
        int cols = 4096;
        float[] matrix = new float[rows * cols];
        float[] vec = new float[cols];
        float[] out = new float[rows];

        for (int i = 0; i < cols; i++) vec[i] = 0.01f * (i % 17);
        for (int i = 0; i < matrix.length; i += 7) matrix[i] = 0.005f;

        try (ForkJoinPool zen5Pool = new ForkJoinPool(6)) {
            for (int w = 0; w < 3; w++) matVecMul(zen5Pool, matrix, vec, out, rows, cols);

            int runs = 20;
            long start = System.nanoTime();
            for (int r = 0; r < runs; r++) {
                matVecMul(zen5Pool, matrix, vec, out, rows, cols);
            }
            double sec = (System.nanoTime() - start) / 1e9;
            double totalFlops = 2.0 * rows * cols * runs;
            double gflops = (totalFlops / 1e9) / sec;

            System.out.printf("=== ZEN-5 6-CORE AVX-512 TURBO (4096x4096 x %d) ===%n", runs);
            System.out.printf("Zeit: %.2f ms | 6-Kern-Durchsatz: %.2f GFLOP/s | Checksum: %.2f%n",
                    sec * 1000.0, gflops, out[0] + out[rows - 1]);
        }
    }

    private static void matVecMul(ForkJoinPool pool, float[] m, float[] v, float[] out, int rows, int cols) throws Exception {
        pool.submit(() -> IntStream.range(0, rows).parallel().forEach(r -> {
            int base = r * cols;
            FloatVector acc = FloatVector.zero(SPECIES);
            int c = 0;
            for (; c <= cols - SPECIES.length(); c += SPECIES.length()) {
                FloatVector vm = FloatVector.fromArray(SPECIES, m, base + c);
                FloatVector vv = FloatVector.fromArray(SPECIES, v, c);
                acc = vm.fma(vv, acc);
            }
            float sum = acc.reduceLanes(VectorOperators.ADD);
            for (; c < cols; c++) sum += m[base + c] * v[c];
            out[r] = sum;
        })).get();
    }
}