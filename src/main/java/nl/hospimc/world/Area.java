package nl.hospimc.world;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** A rectangle of blocks, full height, first and last block included. A hospital's grounds are one or more of these. */
public record Area(int minX, int minZ, int maxX, int maxZ) {
    public static Area around(BlockPos center, int radius) {
        return new Area(center.getX() - radius, center.getZ() - radius, center.getX() + radius, center.getZ() + radius);
    }

    public boolean contains(int x, int z) { return x >= minX && x <= maxX && z >= minZ && z <= maxZ; }

    /** Like contains, but up to margin blocks outside counts too. */
    public boolean near(int x, int z, int margin) { return x >= minX - margin && x <= maxX + margin && z >= minZ - margin && z <= maxZ + margin; }

    /** Free blocks between the two along one axis: 0 = side by side, negative = overlapping. */
    private static int gap(int min, int max, int otherMin, int otherMax) { return Math.max(otherMin - max, min - otherMax) - 1; }

    private int gapX(Area o) { return gap(minX, maxX, o.minX, o.maxX); }

    private int gapZ(Area o) { return gap(minZ, maxZ, o.minZ, o.maxZ); }

    /** The two overlap or lie side by side, so you can walk from one into the other. Only touching at a corner doesn't count. */
    public boolean borders(Area o) { return Math.max(gapX(o), gapZ(o)) <= 0 && Math.min(gapX(o), gapZ(o)) < 0; }

    /** No free block between the two at all, corners included. */
    public boolean tooClose(Area o) { return Math.max(gapX(o), gapZ(o)) <= 0; }

    /** How many blocks this one has to move until it borders the other one. */
    public int distance(Area o) { return borders(o) ? 0 : Math.max(1, Math.max(gapX(o), gapZ(o))); }

    /** How many blocks of this area aren't in any of the others. */
    public int blocksOutside(List<Area> others) {
        int n = 0;
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            boolean covered = false;
            for (Area o : others) if (o.contains(x, z)) { covered = true; break; }
            if (!covered) n++;
        }
        return n;
    }

    /**
     * A straight piece of border. alongX: it runs from x = from to x = to at z = line, else the other way around. These are
     * edges of blocks, so to is one past the last block. far: the grounds end here on the high (south or east) side.
     */
    public record Edge(boolean alongX, int line, int from, int to, boolean far) {}

    /** The outline of all these areas together, without the lines where they meet. */
    public static List<Edge> outline(List<Area> areas) {
        List<Edge> out = new ArrayList<>();
        for (int i = 0; i < areas.size(); i++) {
            Area a = areas.get(i);
            for (boolean alongX : new boolean[]{true, false}) for (boolean far : new boolean[]{false, true}) {
                int row = alongX ? far ? a.maxZ : a.minZ : far ? a.maxX : a.minX, beyond = far ? row + 1 : row - 1;
                int from = alongX ? a.minX : a.minZ, end = (alongX ? a.maxX : a.maxZ) + 1;
                while (from < end) {
                    // Walk along the side, and jump over the parts where another area goes on (or already drew this line).
                    int skipTo = from, stop = end;
                    for (int j = 0; j < areas.size(); j++) {
                        if (j == i) continue;
                        Area o = areas.get(j);
                        int oMin = alongX ? o.minZ : o.minX, oMax = alongX ? o.maxZ : o.maxX, oFrom = alongX ? o.minX : o.minZ, oTo = (alongX ? o.maxX : o.maxZ) + 1;
                        if (!(beyond >= oMin && beyond <= oMax) && !(j < i && (far ? oMax : oMin) == row)) continue;
                        if (oFrom <= from && oTo > from) skipTo = Math.max(skipTo, oTo);
                        else if (oFrom > from) stop = Math.min(stop, oFrom);
                    }
                    if (skipTo > from) { from = skipTo; continue; }
                    out.add(new Edge(alongX, far ? row + 1 : row, from, stop, far));
                    from = stop;
                }
            }
        }
        return out;
    }
}
