package nl.hospimc.client.map;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A remembered square of 512 × 512 blocks, one byte per block (see {@link Terrain#scan}), with a small version of one byte
 * per 4 × 4 blocks for when the map is zoomed out. The small one comes first in the file, so it can be read by itself.
 */
final class MapRegion {
    static final int SIZE = 512, STEP = 4, SMALL = SIZE / STEP;
    private static final int MAGIC = 0x484D4150; // "HMAP"

    final int x, z;
    /** Null when not in memory. */
    byte[] full, small;
    boolean fullAsked, smallAsked, dirty;
    /** The client tick this was last looked at or written to. */
    long used;

    MapRegion(int x, int z) {
        this.x = x;
        this.z = z;
    }

    static String fileName(int x, int z) { return x + "." + z + ".hmap"; }

    /** Puts one scanned chunk in; needs {@link #full}. False when nothing changed. */
    boolean put(int cx, int cz, byte[] colors, boolean northKnown) {
        int ox = cx * 16 & SIZE - 1, oz = cz * 16 & SIZE - 1;
        boolean changed = false;
        for (int r = 0; r < 16; r++) {
            for (int c = 0; c < 16; c++) {
                int i = (oz + r) * SIZE + ox + c;
                byte now = colors[r * 16 + c], old = full[i];
                if (now == old) continue;
                // the edge of what is loaded has no neighbor to shade by: the shade we remember is better
                if (r == 0 && !northKnown && (now & 0xFF) >> 2 == (old & 0xFF) >> 2) continue;
                full[i] = now;
                changed = true;
            }
        }
        if (!changed) return false;
        for (int r = 0; r < 16; r += STEP) for (int c = 0; c < 16; c += STEP)
            small[(oz + r) / STEP * SMALL + (ox + c) / STEP] = mostCommon(ox + c, oz + r);
        dirty = true;
        return true;
    }

    /** The color most of a 4 × 4 square has, so lone flowers and trees don't turn a zoomed out map into noise. */
    private byte mostCommon(int x0, int z0) {
        byte best = 0;
        int bestCount = 0;
        for (int i = 0; i < STEP * STEP; i++) {
            byte b = full[(z0 + i / STEP) * SIZE + x0 + i % STEP];
            if (b == 0) continue;
            int n = 0;
            for (int j = i; j < STEP * STEP; j++) if (full[(z0 + j / STEP) * SIZE + x0 + j % STEP] == b) n++;
            if (n > bestCount) {
                best = b;
                bestCount = n;
            }
        }
        return best;
    }

    /** Written next to the old file first, so a crash halfway never costs you the map. */
    static void write(Path file, byte[] full, byte[] small) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(tmp))) {
            byte[] a = pack(small), b = pack(full);
            out.writeInt(MAGIC);
            out.writeInt(a.length);
            out.write(a);
            out.writeInt(b.length);
            out.write(b);
        }
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    /** {small, full}, or only {small}. */
    static byte[][] read(Path file, boolean withFull) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            if (in.readInt() != MAGIC) throw new IOException("not a map file");
            byte[] small = unpack(in, SMALL * SMALL);
            return withFull ? new byte[][]{small, unpack(in, SIZE * SIZE)} : new byte[][]{small};
        }
    }

    private static byte[] pack(byte[] data) {
        try (Deflater d = new Deflater()) {
            d.setInput(data);
            d.finish();
            byte[] buf = new byte[data.length + 1024];
            int n = 0;
            while (!d.finished()) n += d.deflate(buf, n, buf.length - n);
            return java.util.Arrays.copyOf(buf, n);
        }
    }

    private static byte[] unpack(DataInputStream in, int size) throws IOException {
        int length = in.readInt();
        if (length < 0 || length > size + 1024) throw new IOException("bad length " + length);
        byte[] packed = new byte[length], out = new byte[size];
        in.readFully(packed);
        try (Inflater i = new Inflater()) {
            i.setInput(packed);
            int n = 0;
            while (n < size) {
                int k = i.inflate(out, n, size - n);
                if (k == 0) throw new IOException("incomplete");
                n += k;
            }
        } catch (DataFormatException e) {
            throw new IOException(e);
        }
        return out;
    }
}
