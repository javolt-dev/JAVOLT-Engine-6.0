package de.smarthome.volt;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public class GgufTensorIndex {
    private static final ValueLayout.OfInt LE_INT = ValueLayout.JAVA_INT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfLong LE_LONG = ValueLayout.JAVA_LONG_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);

    public static void inspectTensors(Path ggufPath, int maxPrint) throws Exception {
        try (FileChannel ch = FileChannel.open(ggufPath, StandardOpenOption.READ);
             Arena arena = Arena.ofConfined()) {
            MemorySegment seg = ch.map(FileChannel.MapMode.READ_ONLY, 0, ch.size(), arena);
            long off = 0;
            int magic = seg.get(LE_INT, off); off += 4;
            if (magic != 0x46554747) return;
            off += 4;
            long tensorCount = seg.get(LE_LONG, off); off += 8;
            long kvCount = seg.get(LE_LONG, off); off += 8;

            long alignment = 32;
            for (long i = 0; i < kvCount; i++) {
                String key = readString(seg, off); off += 8 + key.getBytes(StandardCharsets.UTF_8).length;
                int valType = seg.get(LE_INT, off); off += 4;
                if (key.equals("general.alignment") && valType == 4) {
                    alignment = Integer.toUnsignedLong(seg.get(LE_INT, off));
                }
                off = skipValue(seg, off, valType);
            }

            System.out.println("-> Tensor-Anzahl gesamt: " + tensorCount + " | Alignment: " + alignment + " Bytes");
            for (long t = 0; t < Math.min(tensorCount, maxPrint); t++) {
                String name = readString(seg, off); off += 8 + name.getBytes(StandardCharsets.UTF_8).length;
                int nDims = seg.get(LE_INT, off); off += 4;
                StringBuilder dims = new StringBuilder("[");
                for (int d = 0; d < nDims; d++) {
                    if (d > 0) dims.append("x");
                    dims.append(seg.get(LE_LONG, off)); off += 8;
                }
                dims.append("]");
                int ggmlType = seg.get(LE_INT, off); off += 4;
                long tensorOffset = seg.get(LE_LONG, off); off += 8;
                System.out.printf(" [%02d] %-32s | Typ:%2d | Dims:%-16s | Offset: %,d%n",
                        t, name, ggmlType, dims, tensorOffset);
            }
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
            default -> throw new IllegalStateException("Unbekannter GGUF-Typ: " + type);
        };
    }
}