package de.smarthome.volt;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.concurrent.ForkJoinPool;

public class RealLayerInferenceTest {
    private static final ValueLayout.OfInt LE_INT = ValueLayout.JAVA_INT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfLong LE_LONG = ValueLayout.JAVA_LONG_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);

    public static void runFirstRealQ4KLayer() throws Exception {
        Path blobsDir = Path.of("F:\\SmartHome\\volt_models\\blobs");
        Path largestBlob = Files.list(blobsDir)
                .filter(p -> p.getFileName().toString().startsWith("sha256-"))
                .max(Comparator.comparingLong(p -> p.toFile().length()))
                .orElseThrow();

        try (FileChannel ch = FileChannel.open(largestBlob, StandardOpenOption.READ);
             Arena arena = Arena.ofShared();
             ForkJoinPool zen5Pool = new ForkJoinPool(6)) {

            MemorySegment fileSeg = ch.map(FileChannel.MapMode.READ_ONLY, 0, ch.size(), arena);
            long off = 8; // Magic + Version
            long tensorCount = fileSeg.get(LE_LONG, off); off += 8;
            long kvCount = fileSeg.get(LE_LONG, off); off += 8;

            long alignment = 32;
            for (long i = 0; i < kvCount; i++) {
                String key = readString(fileSeg, off); off += 8 + key.getBytes(StandardCharsets.UTF_8).length;
                int valType = fileSeg.get(LE_INT, off); off += 4;
                if (key.equals("general.alignment") && valType == 4) {
                    alignment = Integer.toUnsignedLong(fileSeg.get(LE_INT, off));
                }
                off = skipValue(fileSeg, off, valType);
            }

            String targetName = null;
            int cols = 0, rows = 0;
            long targetRelOffset = -1;

            for (long t = 0; t < tensorCount; t++) {
                String name = readString(fileSeg, off); off += 8 + name.getBytes(StandardCharsets.UTF_8).length;
                int nDims = fileSeg.get(LE_INT, off); off += 4;
                long d0 = fileSeg.get(LE_LONG, off); off += 8;
                long d1 = (nDims > 1) ? fileSeg.get(LE_LONG, off) : 1;
                if (nDims > 1) off += 8 * (nDims - 1);
                int ggmlType = fileSeg.get(LE_INT, off); off += 4;
                long tOffset = fileSeg.get(LE_LONG, off); off += 8;

                // Suche ersten echten Q4_K-Layer (Typ 12), z. B. blk.0.ffn_gate.weight
                if (targetName == null && ggmlType == 12 && name.startsWith("blk.0.")) {
                    targetName = name;
                    cols = (int) d0;
                    rows = (int) d1;
                    targetRelOffset = tOffset;
                }
            }

            long dataStart = (off + alignment - 1) & ~(alignment - 1);
            long layerByteSize = (long) rows * (cols / 256) * 144;
            MemorySegment layerSlice = fileSeg.asSlice(dataStart + targetRelOffset, layerByteSize);

            float[] hiddenState = new float[cols];
            for (int i = 0; i < cols; i++) hiddenState[i] = 0.01f * ((i % 19) - 9);
            float[] layerOut = new float[rows];

            long t0 = System.nanoTime();
            Q4KZen5Kernel.matVecQ4K(zen5Pool, layerSlice, hiddenState, layerOut, rows, cols);
            double ms = (System.nanoTime() - t0) / 1e6;

            System.out.printf("=== ECHTER GGUF LAYER-DURCHLAUF (%s) ===%n", targetName);
            System.out.printf("Modell-Blob: %s | Matrix: [%d x %d] (Q4_K, %.2f MB)%n",
                    largestBlob.getFileName().toString().substring(0, 18) + "...", rows, cols, layerByteSize / 1e6);
            System.out.printf("NVMe Memory-Mapped -> Zen-5 AVX-512 Zeit: %.2f ms | Output[0..2]: [%.4f, %.4f, %.4f]%n",
                    ms, layerOut[0], layerOut[1], layerOut[2]);
        }
    }

    private static String readString(MemorySegment seg, long off) {
        int len = (int) seg.get(LE_LONG, off);
        byte[] buf = new byte[len];
        MemorySegment.copy(seg, ValueLayout.JAVA_BYTE, off + 8, buf, 0, len);
        return new String(buf, StandardCharsets.UTF_8);
    }

    private static long skipValue(MemorySegment seg, long off, int type) {
        return switch (type) {
            case 0, 1, 7 -> off + 1;
            case 2, 3 -> off + 2;
            case 4, 5, 6 -> off + 4;
            case 10, 11, 12 -> off + 8;
            case 8 -> off + 8 + seg.get(LE_LONG, off);
            case 9 -> {
                int elemType = seg.get(LE_INT, off);
                long count = seg.get(LE_LONG, off + 4);
                long cur = off + 12;
                for (long i = 0; i < count; i++) cur = skipValue(seg, cur, elemType);
                yield cur;
            }
            default -> throw new IllegalStateException("Unbekannter Typ: " + type);
        };
    }
}