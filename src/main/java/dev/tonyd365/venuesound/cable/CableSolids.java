package dev.tonyd365.venuesound.cable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The solid boxes a cable can't pass, and the swept move that keeps its points out of them: a point
 * is followed along its whole way, so it can't jump a wall however fast it moves.
 */
public final class CableSolids {

    /** Where the boxes come from (the world; a made-up room in tests). */
    public interface Source {
        /** Collision boxes of one block in world coordinates; null when the block isn't loaded. */
        AABB[] boxes(int x, int y, int z);
    }

    static final double RADIUS = 0.04;
    private static final double EPS = 1.0E-6;
    private static final AABB[] NONE = new AABB[0];

    private final Source source;
    private final Map<Long, AABB[]> cache = new HashMap<>();

    public CableSolids(Source source) {
        this.source = source;
    }

    public CableSolids(Level level) {
        this((x, y, z) -> {
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.isLoaded(pos)) {
                return null;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                return NONE;
            }
            VoxelShape shape = state.getCollisionShape(level, pos);
            return shape.isEmpty() ? NONE : shape.toAabbs().stream().map(b -> b.move(x, y, z)).toArray(AABB[]::new);
        });
    }

    private AABB[] at(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        AABB[] b = cache.get(key);
        if (b == null) {
            b = source.boxes(x, y, z);
            if (b == null) {
                b = new AABB[]{new AABB(x, y, z, x + 1, y + 1, z + 1)}; // unloaded: solid
            }
            cache.put(key, b);
        }
        return b;
    }

    boolean loaded(Vec3 p) {
        return source.boxes((int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z)) != null;
    }

    /** The boxes between two points and {@code margin} round them, grown by the cable's radius. */
    AABB[] near(Vec3 a, Vec3 b, double margin) {
        double m = margin + RADIUS;
        int x0 = (int) Math.floor(Math.min(a.x, b.x) - m), x1 = (int) Math.floor(Math.max(a.x, b.x) + m);
        int y0 = (int) Math.floor(Math.min(a.y, b.y) - m) - 1, y1 = (int) Math.floor(Math.max(a.y, b.y) + m); // fences reach up
        int z0 = (int) Math.floor(Math.min(a.z, b.z) - m), z1 = (int) Math.floor(Math.max(a.z, b.z) + m);
        List<AABB> out = new ArrayList<>();
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    for (AABB box : at(x, y, z)) {
                        out.add(box.inflate(RADIUS));
                    }
                }
            }
        }
        return out.toArray(NONE);
    }

    static boolean inside(Vec3 p, AABB b) {
        return p.x > b.minX + EPS && p.x < b.maxX - EPS && p.y > b.minY + EPS && p.y < b.maxY - EPS && p.z > b.minZ + EPS && p.z < b.maxZ - EPS;
    }

    static boolean inside(Vec3 p, AABB[] boxes) {
        for (AABB b : boxes) {
            if (inside(p, b)) {
                return true;
            }
        }
        return false;
    }

    /** The point {@code from} gets to on its way to {@code to}: down or up first, then sideways. */
    static Vec3 sweep(Vec3 from, Vec3 to, AABB[] boxes) {
        double y = axis(1, from.x, from.y, from.z, to.y, boxes);
        double x = axis(0, from.x, y, from.z, to.x, boxes);
        double z = axis(2, x, y, from.z, to.z, boxes);
        if (x != to.x || z != to.z) {
            // a low edge (carpet, slab): step up onto it
            for (AABB b : boxes) {
                double up = b.maxY - y;
                if (up <= 0 || up > 0.55) {
                    continue;
                }
                double y2 = axis(1, x, y, z, b.maxY + EPS, boxes);
                if (y2 < b.maxY) {
                    continue;
                }
                double x2 = axis(0, x, y2, z, to.x, boxes), z2 = axis(2, x2, y2, z, to.z, boxes);
                if (Math.abs(x2 - x) + Math.abs(z2 - z) > 1.0E-3) {
                    return new Vec3(x2, y2, z2);
                }
            }
        }
        return new Vec3(x, y, z);
    }

    /** Moves along one axis until a box is in the way; boxes the point is already inside don't count. */
    private static double axis(int axis, double x, double y, double z, double to, AABB[] boxes) {
        double from = axis == 0 ? x : axis == 1 ? y : z;
        for (AABB b : boxes) {
            if (axis != 0 && (x <= b.minX + EPS || x >= b.maxX - EPS) || axis != 1 && (y <= b.minY + EPS || y >= b.maxY - EPS)
                    || axis != 2 && (z <= b.minZ + EPS || z >= b.maxZ - EPS)) {
                continue;
            }
            double lo = axis == 0 ? b.minX : axis == 1 ? b.minY : b.minZ, hi = axis == 0 ? b.maxX : axis == 1 ? b.maxY : b.maxZ;
            if (to > from && from <= lo + EPS && to > lo) {
                to = Math.max(from, lo);
            } else if (to < from && from >= hi - EPS && to < hi) {
                to = Math.min(from, hi);
            }
        }
        return to;
    }

    /** Moves a point out of the boxes it is inside by the nearest open face; unchanged when there is none. */
    static Vec3 eject(Vec3 p, AABB[] boxes) {
        Vec3 best = p;
        double bestD = Double.MAX_VALUE;
        for (AABB b : boxes) {
            if (!inside(p, b)) {
                continue;
            }
            Vec3[] outs = {new Vec3(p.x, b.maxY, p.z), new Vec3(b.minX, p.y, p.z), new Vec3(b.maxX, p.y, p.z),
                new Vec3(p.x, p.y, b.minZ), new Vec3(p.x, p.y, b.maxZ), new Vec3(p.x, b.minY, p.z)};
            for (Vec3 o : outs) {
                double d = o.distanceToSqr(p);
                if (d < bestD && !inside(o, boxes)) {
                    bestD = d;
                    best = o;
                }
            }
        }
        return best;
    }

    /** Whether the line between two points goes through a block (grazing a corner by half the cable is fine). */
    static boolean crosses(Vec3 a, Vec3 b, AABB[] near, AABB[] more) {
        for (int k = 0; k < 2; k++) {
            for (AABB box : k == 0 ? near : more) {
                double t0 = 0, t1 = 1;
                for (int ax = 0; ax < 3 && t0 < t1; ax++) {
                    double o = ax == 0 ? a.x : ax == 1 ? a.y : a.z, d = (ax == 0 ? b.x : ax == 1 ? b.y : b.z) - o;
                    double lo = (ax == 0 ? box.minX : ax == 1 ? box.minY : box.minZ) + RADIUS * 1.2;
                    double hi = (ax == 0 ? box.maxX : ax == 1 ? box.maxY : box.maxZ) - RADIUS * 1.2;
                    if (Math.abs(d) < 1.0E-9) {
                        if (o <= lo || o >= hi) {
                            t1 = -1;
                        }
                        continue;
                    }
                    double u = (lo - o) / d, v = (hi - o) / d;
                    t0 = Math.max(t0, Math.min(u, v));
                    t1 = Math.min(t1, Math.max(u, v));
                }
                if (t0 < t1) {
                    return true;
                }
            }
        }
        return false;
    }

    /** One sweep on its own (laying cables out, hands, joints). */
    public Vec3 move(Vec3 from, Vec3 to) {
        return sweep(from, to, near(from, to, 0.6));
    }
}
