package de.smarthome.volt.gguf;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public class GgufHeaderReader {
    private static final int GGUF_MAGIC = 0x46554747;
    private static final ValueLayout.OfInt INT_LE = ValueLayout.JAVA_INT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfLong LONG_LE = ValueLayout.JAVA_LONG_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);

    public static void readHeader(Path modelPath) throws IOException {
        try (FileChannel channel = FileChannel.open(modelPath, StandardOpenOption.READ);
             Arena arena = Arena.ofConfined()) {

            MemorySegment segment = channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size(), arena);
            int magic = segment.get(INT_LE, 0);
            if (magic != GGUF_MAGIC) return;

            int version = segment.get(INT_LE, 4);
            long tensorCount = segment.get(LONG_LE, 8);
            long metadataKvCount = segment.get(LONG_LE, 16);
            long offset = 24;

            System.out.printf(" [GGUF v%d] Tensoren: %d | Metadaten: %d | Groesse: %.2f GB%n",
                    version, tensorCount, metadataKvCount, channel.size() / (1025.2 * 1024 * 1024));

            for (long i = 0; i < metadataKvCount; i++) {
                String key = readString(segment, offset);
                offset += 8 + key.length();
                int valueType = segment.get(INT_LE, offset);
                offset += 4;

                if (valueType == 8) {
                    String val = readString(segment, offset);
                    offset += 8 + val.length();
                    if (key.contains("architecture") || key.contains("name")) {
                        System.out.printf(" -> %s = %s%n", key, val);
                    }
                } else {
                    offset = skipValue(segment, offset, valueType);
                }
            }
        }
    }

    private static String readString(MemorySegment segment, long offset) {
        long len = segment.get(LONG_LE, offset);
        byte[] bytes = segment.asSlice(offset + 8, len).toArray(ValueLayout.JAVA_BYTE);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static long skipValue(MemorySegment segment, long offset, int type) {
        return switch (type) {
            case 0, 1, 7 -> offset + 1;
            case 2, 3 -> offset + 2;
            case 4, 5, 6 -> offset + 4;
            case 10, 11, 12 -> offset + 8;
            case 9 -> {
                int elemType = segment.get(INT_LE, offset);
                long count = segment.get(LONG_LE, offset + 4);
                long current = offset + 12;
                for (long i = 0; i < count; i++) {
                    if (elemType == 8) {
                        current += 8 + segment.get(LONG_LE, current);
                    } else {
                        current = skipValue(segment, current, elemType);
                    }
                }
                yield current;
            }
            default -> throw new UnsupportedOperationException("Unbekannter GGUF Typ: " + type);
        };
    }
}
