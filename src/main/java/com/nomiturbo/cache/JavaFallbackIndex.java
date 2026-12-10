package com.nomiturbo.cache;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class JavaFallbackIndex implements AutoCloseable {

    private static final int MAGIC = 0x49544D4E;
    private static final int VERSION = 1;

    private RandomAccessFile raf;
    private MappedByteBuffer buf;
    private int entryCount;
    private int stringPoolOffset;
    private int entryTableOffset;

    public static boolean write(File file, String[] entries) {
        int count = entries.length;
        byte[][] utf8 = new byte[count][];
        int poolSize = 0;
        for (int i = 0; i < count; i++) {
            String s = entries[i] == null ? "" : entries[i].toLowerCase(Locale.ROOT);
            utf8[i] = s.getBytes(StandardCharsets.UTF_8);
            poolSize += utf8[i].length;
        }

        int padPool = (8 - ((64 + poolSize) & 7)) & 7;
        int entryTableOffset = 64 + poolSize + padPool;
        int bucketTableOffset = entryTableOffset + count * 8;
        int postingsOffset = bucketTableOffset;

        ByteBuffer header = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN);
        header.putInt(MAGIC);
        header.putInt(VERSION);
        header.putInt(count);
        header.putInt(0);
        header.putLong(64L);
        header.putLong(poolSize);
        header.putLong(entryTableOffset);
        header.putLong(bucketTableOffset);
        header.putLong(postingsOffset);
        header.putInt(0);
        header.putInt(0);

        File tmp = new File(file.getAbsolutePath() + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(header.array());
            for (byte[] b : utf8) fos.write(b);
            if (padPool > 0) fos.write(new byte[padPool]);

            ByteBuffer table = ByteBuffer.allocate(count * 8).order(ByteOrder.LITTLE_ENDIAN);
            int off = 0;
            for (byte[] b : utf8) {
                table.putInt(off);
                table.putInt(b.length);
                off += b.length;
            }
            fos.write(table.array());
            fos.flush();
        } catch (IOException e) {
            return false;
        }

        if (file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
        return tmp.renameTo(file);
    }

    public boolean open(File file) {
        close();
        try {
            raf = new RandomAccessFile(file, "r");
            buf = raf.getChannel().map(FileChannel.MapMode.READ_ONLY, 0, raf.length());
            buf.order(ByteOrder.LITTLE_ENDIAN);
            if (buf.getInt(0) != MAGIC || buf.getInt(4) != VERSION) {
                close();
                return false;
            }
            entryCount = buf.getInt(8);
            stringPoolOffset = (int) buf.getLong(16);
            entryTableOffset = (int) buf.getLong(32);
            return true;
        } catch (IOException e) {
            close();
            return false;
        }
    }

    public int[] query(String queryStr, int maxResults) {
        if (buf == null || queryStr == null) return new int[0];
        String[] tokens = queryStr.toLowerCase(Locale.ROOT).trim().split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) return new int[0];

        List<Integer> hits = new ArrayList<>();
        for (int id = 0; id < entryCount; id++) {
            int descOff = entryTableOffset + id * 8;
            int strOff = buf.getInt(descOff);
            int strLen = buf.getInt(descOff + 4);
            byte[] bytes = new byte[strLen];
            for (int i = 0; i < strLen; i++) {
                bytes[i] = buf.get(stringPoolOffset + strOff + i);
            }
            String text = new String(bytes, StandardCharsets.UTF_8);
            boolean match = true;
            for (String tok : tokens) {
                if (!text.contains(tok)) {
                    match = false;
                    break;
                }
            }
            if (match) {
                hits.add(id);
                if (maxResults > 0 && hits.size() >= maxResults) break;
            }
        }

        int[] out = new int[hits.size()];
        for (int i = 0; i < hits.size(); i++) out[i] = hits.get(i);
        return out;
    }

    @Override
    public void close() {
        buf = null;
        if (raf != null) {
            try {
                raf.close();
            } catch (IOException ignored) {
            }
            raf = null;
        }
    }
}
