package io.github.virtuouz.slop.bosses.shatter;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.reset.JsonFields;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One part of an arena that can break away, from {@code data/<namespace>/arena_break/<name>.json}:
 * all that lies on one side of a line, with a ragged edge, and never the middle. The same on the
 * server and in a player's game.
 */
public final class BreakShape {
    static final int MAX_RADIUS = 256;

    /** How a column of blocks lies to the shape. */
    enum Column {
        OUTSIDE,
        INSIDE,
        /** On its edge, or partly spared: each block has to be asked. */
        MIXED
    }

    private final ResourceLocation id;
    private final String json;
    private final ResourceLocation area;
    private final int centerX;
    private final int centerZ;
    private final int radius;
    private final int minY;
    private final int maxY;
    private final double towardX;
    private final double towardZ;
    private final double from;
    private final double middle;
    private final double ragged;
    private final double blowAt;
    private final double blowLength;
    private final double warningSeconds;
    private final double breakSpeed;
    private final double restoreSpeed;
    private final List<AABB> spares = new ArrayList<>();
    private final SimplexNoise noise;
    // Only the server asks, and only once: finding them takes some milliseconds.
    private List<ChunkPos> chunks;

    private BreakShape(ResourceLocation id, JsonElement element) {
        this.id = id;
        json = element.toString();
        JsonFields fields = new JsonFields(element, id.toString());
        area = fields.id("area");
        int[] center = fields.integers("center", 2);
        centerX = center[0];
        centerZ = center[1];
        radius = fields.integer("radius", 1, MAX_RADIUS);
        minY = fields.integer("min_y", -2048, 2047);
        maxY = fields.integer("max_y", minY, 2047);
        int[] toward = fields.integers("toward", 2);
        double length = Math.hypot(toward[0], toward[1]);
        if (length == 0) {
            throw new JsonParseException(fields.where("toward") + " must point somewhere");
        }
        towardX = toward[0] / length;
        towardZ = toward[1] / length;
        from = fields.number("from", 0, MAX_RADIUS);
        middle = fields.number("middle", 4, MAX_RADIUS);
        ragged = fields.number("ragged", 0, 32);
        blowAt = fields.number("blow", 0, MAX_RADIUS);
        blowLength = fields.number("blow_length", 0, 2 * MAX_RADIUS);
        warningSeconds = fields.number("warning_seconds", 1, 120);
        breakSpeed = fields.number("break_blocks_per_second", 1, 200);
        restoreSpeed = fields.number("restore_blocks_per_second", 1, 200);
        for (JsonElement entry : fields.array("spares")) {
            JsonFields box = new JsonFields(entry, fields.where("spares"));
            int[] a = box.integers("from", 3);
            int[] b = box.integers("to", 3);
            box.done();
            spares.add(new AABB(a[0], a[1], a[2], b[0], b[1], b[2]));
        }
        noise = new SimplexNoise(RandomSource.create(fields.integer("seed", 0, Integer.MAX_VALUE)));
        fields.done();
    }

    /**
     * @throws JsonParseException if anything in it is missing, unknown or wrong
     */
    public static BreakShape parse(ResourceLocation id, String json) {
        return new BreakShape(id, JsonParser.parseString(json));
    }

    public ResourceLocation id() {
        return id;
    }

    /** All of its file, for whoever has to know it later or elsewhere. */
    public String json() {
        return json;
    }

    /** The {@code arena_reset} area whose rules say what of the players' goes. */
    ResourceLocation area() {
        return area;
    }

    int minY() {
        return minY;
    }

    int maxY() {
        return maxY;
    }

    public int warningTicks() {
        return Mth.ceil(warningSeconds * 20);
    }

    public double breakSpeed() {
        return breakSpeed;
    }

    double restoreSpeed() {
        return restoreSpeed;
    }

    /** The middle of the arena, at no height. */
    Vec3 center() {
        return new Vec3(centerX + 0.5, 0, centerZ + 0.5);
    }

    /** Where the blow falls if nobody says otherwise, at no height. */
    Vec3 blow() {
        return center().add(towardX * blowAt, 0, towardZ * blowAt);
    }

    /** What a blow on this place strikes: a line across the way in which the part lies. */
    public Blow line(Vec3 at) {
        return new Blow(at, new Vec3(-towardZ, 0, towardX).scale(blowLength / 2));
    }

    /** A place for what is saved from the part: on the side it lay, within what never breaks. */
    Vec3 safe(Vec3 of) {
        Vec3 way = new Vec3(of.x - centerX - 0.5, 0, of.z - centerZ - 0.5);
        return way.lengthSqr() < 1 ? center() : center().add(way.normalize().scale(middle * 0.6));
    }

    /**
     * How far within the part a column lies, less than 0 outside, before the edge is made ragged.
     */
    private double depth(double x, double z) {
        double dx = x + 0.5 - centerX - 0.5;
        double dz = z + 0.5 - centerZ - 0.5;
        double away = Math.hypot(dx, dz);
        if (away > radius) {
            return Double.NEGATIVE_INFINITY;
        }
        // However ragged, the edge stays out of the middle.
        return Math.min(dx * towardX + dz * towardZ - from, away - middle - ragged);
    }

    private double wander(double x, double z) {
        return ragged
                * 0.75
                * Math.clamp(
                        0.7 * noise.getValue(x / 17, z / 17) + 0.3 * noise.getValue(x / 5, z / 5),
                        -1,
                        1);
    }

    Column column(int x, int z) {
        double depth = depth(x, z);
        if (depth <= -ragged) {
            return Column.OUTSIDE;
        }
        for (AABB spare : spares) {
            if (x >= spare.minX && x <= spare.maxX && z >= spare.minZ && z <= spare.maxZ) {
                return Column.MIXED;
            }
        }
        if (depth < ragged) {
            depth += wander(x, z);
            if (Math.abs(depth) < ragged * 0.25) {
                return Column.MIXED;
            }
        }
        return depth >= 0 ? Column.INSIDE : Column.OUTSIDE;
    }

    /** Whether a block is part of what breaks away. */
    public boolean contains(int x, int y, int z) {
        if (y < minY || y > maxY) {
            return false;
        }
        Column column = column(x, z);
        if (column != Column.MIXED) {
            return column == Column.INSIDE;
        }
        for (AABB spare : spares) {
            if (x >= spare.minX
                    && x <= spare.maxX
                    && y >= spare.minY
                    && y <= spare.maxY
                    && z >= spare.minZ
                    && z <= spare.maxZ) {
                return false;
            }
        }
        double depth = depth(x, z);
        if (depth < ragged) {
            depth += wander(x, z);
            // The broken face is rough from top to bottom as well.
            depth += ragged * 0.25 * Math.clamp(noise.getValue(x / 6.0, y / 6.0, z / 6.0), -1, 1);
        }
        return depth >= 0;
    }

    /** Every chunk that some of it may be in. */
    List<ChunkPos> chunks() {
        if (chunks == null) {
            chunks = findChunks();
        }
        return chunks;
    }

    private List<ChunkPos> findChunks() {
        List<ChunkPos> found = new ArrayList<>();
        ChunkPos.rangeClosed(
                        new ChunkPos((centerX - radius) >> 4, (centerZ - radius) >> 4),
                        new ChunkPos((centerX + radius) >> 4, (centerZ + radius) >> 4))
                .filter(this::touches)
                .forEach(found::add);
        return found;
    }

    private boolean touches(ChunkPos chunk) {
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                if (column(x, z) != Column.OUTSIDE) {
                    return true;
                }
            }
        }
        return false;
    }
}
