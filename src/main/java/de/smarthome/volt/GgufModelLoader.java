package de.smarthome.volt;

import java.lang.foreign.*;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class GgufModelLoader {
    private static final ValueLayout.OfInt LE_INT = ValueLayout.JAVA_INT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfLong LE_LONG = ValueLayout.JAVA_LONG_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfFloat LE_FLOAT = ValueLayout.JAVA_FLOAT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);

    public record TensorInfo(String name, long d0, long d1, int ggmlType, MemorySegment data) {}

    public final MemorySegment fileSeg;
    public final Map<String, TensorInfo> tensors = new HashMap<>();
    public int dim = 5120, nLayers = 48, nHeads = 40, nKvHeads = 8, vocabSize = 151936;
    public float rmsEps = 1e-6f, ropeTheta = 1000000.0f;

    public GgufModelLoader(Path ggufPath, Arena arena) throws Exception {
        try (FileChannel ch = FileChannel.open(ggufPath, StandardOpenOption.READ)) {
            this.fileSeg = ch.map(FileChannel.MapMode.READ_ONLY, 0, ch.size(), arena);
        }
        long off = 8;
        long tensorCount = fileSeg.get(LE_LONG, off); off += 8;
        long kvCount = fileSeg.get(LE_LONG, off); off += 8;
        long alignment = 32;

        for (long i = 0; i < kvCount; i++) {
            String key = readString(fileSeg, off); off += 8 + key.getBytes(StandardCharsets.UTF_8).length;
            int valType = fileSeg.get(LE_INT, off); off += 4;
            if (valType == 4) {
                int v = fileSeg.get(LE_INT, off);
                if (key.equals("general.alignment")) alignment = Integer.toUnsignedLong(v);
                else if (key.endsWith(".embedding_length")) dim = v;
                else if (key.endsWith(".block_count")) nLayers = v;
                else if (key.endsWith(".attention.head_count")) nHeads = v;
                else if (key.endsWith(".attention.head_count_kv")) nKvHeads = v;
            } else if (valType == 6) {
                float f = fileSeg.get(LE_FLOAT, off);
                if (key.endsWith(".attention.layer_norm_rms_epsilon")) rmsEps = f;
                else if (key.endsWith(".rope.freq_base")) ropeTheta = f;
            }
            off = skipValue(fileSeg, off, valType);
        }

        record RawT(String name, long d0, long d1, int type, long relOff) {}
        List<RawT> rawList = new ArrayList<>((int) tensorCount);
        for (long t = 0; t < tensorCount; t++) {
            String name = readString(fileSeg, off); off += 8 + name.getBytes(StandardCharsets.UTF_8).length;
            int nDims = fileSeg.get(LE_INT, off); off += 4;
            long d0 = fileSeg.get(LE_LONG, off); off += 8;
            long d1 = (nDims > 1) ? fileSeg.get(LE_LONG, off) : 1;
            if (nDims > 1) off += 8 * (nDims - 1);
            int ggmlType = fileSeg.get(LE_INT, off); off += 4;
            long relOff = fileSeg.get(LE_LONG, off); off += 8;
            rawList.add(new RawT(name, d0, d1, ggmlType, relOff));
        }

        long dataStart = (off + alignment - 1) & ~(alignment - 1);
        for (int i = 0; i < rawList.size(); i++) {
            RawT rt = rawList.get(i);
            long absStart = dataStart + rt.relOff;
            long absEnd = (i + 1 < rawList.size()) ? (dataStart + rawList.get(i + 1).relOff) : fileSeg.byteSize();
            tensors.put(rt.name, new TensorInfo(rt.name, rt.d0, rt.d1, rt.type, fileSeg.asSlice(absStart, absEnd - absStart)));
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
            default -> throw new IllegalStateException("Typ: " + type);
        };
    }
}