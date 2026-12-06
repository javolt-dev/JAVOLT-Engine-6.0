package de.smarthome.volt;

import java.lang.foreign.*;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class GgufTokenizer {
    private static final ValueLayout.OfInt LE_INT = ValueLayout.JAVA_INT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfLong LE_LONG = ValueLayout.JAVA_LONG_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);

    private final List<String> idToToken = new ArrayList<>();
    private final Map<String, Integer> tokenToId = new HashMap<>();
    private final Map<String, Integer> mergeRanks = new HashMap<>();

    public void loadFromGguf(Path ggufPath) throws Exception {
        try (FileChannel ch = FileChannel.open(ggufPath, StandardOpenOption.READ);
             Arena arena = Arena.ofConfined()) {
            MemorySegment seg = ch.map(FileChannel.MapMode.READ_ONLY, 0, ch.size(), arena);
            long off = 16;
            long kvCount = seg.get(LE_LONG, off); off += 8;

            for (long i = 0; i < kvCount; i++) {
                String key = readString(seg, off); off += 8 + key.getBytes(StandardCharsets.UTF_8).length;
                int valType = seg.get(LE_INT, off); off += 4;
                if (key.equals("tokenizer.ggml.tokens") && valType == 9) {
                    long count = seg.get(LE_LONG, off + 4);
                    long cur = off + 12;
                    for (long t = 0; t < count; t++) {
                        String tok = readString(seg, cur);
                        idToToken.add(tok);
                        tokenToId.putIfAbsent(tok, (int) t);
                        cur += 8 + tok.getBytes(StandardCharsets.UTF_8).length;
                    }
                    off = cur;
                } else if (key.equals("tokenizer.ggml.merges") && valType == 9) {
                    long count = seg.get(LE_LONG, off + 4);
                    long cur = off + 12;
                    for (long m = 0; m < count; m++) {
                        String merge = readString(seg, cur);
                        mergeRanks.putIfAbsent(merge, (int) m);
                        cur += 8 + merge.getBytes(StandardCharsets.UTF_8).length;
                    }
                    off = cur;
                } else {
                    off = skipValue(seg, off, valType);
                }
            }
        }
    }

    private static String toQwenBpeChars(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(bytes.length);
        for (byte b : bytes) {
            int u = b & 0xFF;
            if (u == 0x20) sb.append('\u0120');
            else if (u == 0x0A) sb.append('\u010A');
            else if (u == 0x0D) sb.append('\u010D');
            else if (u == 0x09) sb.append('\u0109');
            else if (u >= 33 && u <= 126) sb.append((char) u);
            else sb.append((char) (256 + u));
        }
        return sb.toString();
    }

    private static String fromQwenBpeChars(String bpe) {
        StringBuilder sb = new StringBuilder(bpe.length());
        for (int i = 0; i < bpe.length(); i++) {
            char c = bpe.charAt(i);
            if (c == '\u0120') sb.append(' ');
            else if (c == '\u010A') sb.append('\n');
            else if (c == '\u010D') sb.append('\r');
            else if (c == '\u0109') sb.append('\t');
            else if (c >= 256 && c <= 511) sb.append((char) (c - 256));
            else sb.append(c);
        }
        return sb.toString();
    }

    public List<Integer> encodeSimple(String text) {
        String norm = toQwenBpeChars(text);
        if (norm.isEmpty()) return List.of();
        List<String> symbols = new ArrayList<>(norm.length());
        for (int i = 0; i < norm.length(); i++) symbols.add(String.valueOf(norm.charAt(i)));

        while (symbols.size() > 1) {
            int bestRank = Integer.MAX_VALUE;
            int bestIdx = -1;
            for (int i = 0; i < symbols.size() - 1; i++) {
                Integer rank = mergeRanks.get(symbols.get(i) + " " + symbols.get(i + 1));
                if (rank != null && rank < bestRank) {
                    bestRank = rank;
                    bestIdx = i;
                }
            }
            if (bestIdx == -1) break;
            symbols.set(bestIdx, symbols.get(bestIdx) + symbols.get(bestIdx + 1));
            symbols.remove(bestIdx + 1);
        }

        List<Integer> ids = new ArrayList<>(symbols.size());
        for (String s : symbols) {
            Integer id = tokenToId.get(s);
            if (id != null) ids.add(id);
            else {
                for (int i = 0; i < s.length(); i++) {
                    ids.add(tokenToId.getOrDefault(String.valueOf(s.charAt(i)), 0));
                }
            }
        }
        return ids;
    }

    public String decode(List<Integer> ids) {
        StringBuilder sb = new StringBuilder();
        for (int id : ids) {
            if (id >= 0 && id < idToToken.size()) sb.append(idToToken.get(id));
        }
        return fromQwenBpeChars(sb.toString());
    }

    public int vocabSize() { return idToToken.size(); }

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
