package de.smarthome.volt;

import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;

public class Zen5TransformerMath {
    private static final VectorSpecies<Float> SPECIES = FloatVector.SPECIES_512;

    public static void rmsNorm(float[] out, float[] x, float[] weight, float eps) {
        int n = x.length;
        FloatVector acc = FloatVector.zero(SPECIES);
        int i = 0;
        for (; i <= n - SPECIES.length(); i += SPECIES.length()) {
            FloatVector vx = FloatVector.fromArray(SPECIES, x, i);
            acc = vx.fma(vx, acc);
        }
        float ss = acc.reduceLanes(VectorOperators.ADD);
        for (; i < n; i++) ss += x[i] * x[i];
        float invRms = 1.0f / (float) Math.sqrt((ss / n) + eps);

        FloatVector vScale = FloatVector.broadcast(SPECIES, invRms);
        i = 0;
        for (; i <= n - SPECIES.length(); i += SPECIES.length()) {
            FloatVector vx = FloatVector.fromArray(SPECIES, x, i);
            FloatVector vw = FloatVector.fromArray(SPECIES, weight, i);
            vx.mul(vScale).mul(vw).intoArray(out, i);
        }
        for (; i < n; i++) out[i] = x[i] * invRms * weight[i];
    }

    public static void applyRope(float[] vec, int pos, int headDim, float thetaBase) {
        int half = headDim / 2;
        for (int i = 0; i < vec.length; i += headDim) {
            for (int j = 0; j < half; j++) {
                double freq = 1.0 / Math.pow(thetaBase, (2.0 * j) / headDim);
                double angle = pos * freq;
                float cos = (float) Math.cos(angle);
                float sin = (float) Math.sin(angle);
                float v0 = vec[i + j];
                float v1 = vec[i + j + half];
                vec[i + j] = v0 * cos - v1 * sin;
                vec[i + j + half] = v0 * sin + v1 * cos;
            }
        }
    }

    public static void swiglu(float[] gate, float[] up) {
        for (int i = 0; i < gate.length; i++) {
            float g = gate[i];
            float silu = g / (1.0f + (float) Math.exp(-g));
            gate[i] = silu * up[i];
        }
    }

    public static void softmax(float[] x, int size) {
        float max = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < size; i++) if (x[i] > max) max = x[i];
        float sum = 0.0f;
        for (int i = 0; i < size; i++) {
            x[i] = (float) Math.exp(x[i] - max);
            sum += x[i];
        }
        float invSum = 1.0f / sum;
        for (int i = 0; i < size; i++) x[i] *= invSum;
    }

    public static void runSelfTest() {}
}
