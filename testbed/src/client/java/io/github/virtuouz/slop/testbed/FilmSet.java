package io.github.virtuouz.slop.testbed;

import java.lang.ref.WeakReference;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Disposable BossShots worlds only. The origin is the block of air at the actor's feet. */
public enum FilmSet {
    OFF(0, 0, 0, 0),
    ARENA(18000, 0x553B70, 61, 0xB787FF),
    PLAIN(13000, 0x7894BC, 46, 0x8AA4FF),
    CAVE(18000, 0x130500, 23, 0x683C2B);

    public final long time;
    public final int fog;
    public final int distance;
    private final int light;
    BlockPos centre;
    long start;
    private static FilmSet selected = OFF;
    private static WeakReference<Level> scene = new WeakReference<>(null);

    FilmSet(long time, int fog, int distance, int light) {
        this.time = time;
        this.fog = fog;
        this.distance = distance;
        this.light = light;
    }

    public static FilmSet current() {
        return selected != OFF
                        && Minecraft.getInstance().level != null
                        && Minecraft.getInstance().level == scene.get()
                ? selected
                : OFF;
    }

    static boolean run(Minecraft game, MinecraftServer server, String line) {
        if (!line.startsWith("filmset ")) {
            return false;
        }
        String[] args = line.split(" ");
        FilmSet set = valueOf(args[1].toUpperCase(Locale.ROOT));
        if (args.length == 5 && set != OFF) {
            BlockPos origin =
                    new BlockPos(
                            Integer.parseInt(args[2]),
                            Integer.parseInt(args[3]),
                            Integer.parseInt(args[4]));
            var dimension = game.level.dimension();
            set.centre = origin;
            server.execute(() -> set.build(server.getLevel(dimension), origin));
        } else if (args.length != 2) {
            throw new IllegalArgumentException(line);
        }
        selected = set;
        set.start = game.level.getGameTime();
        scene = new WeakReference<>(game.level);
        return true;
    }

    // The light map stores ABGR. Leave the hottest torchlight near white.
    public int color(int torch, int sky) {
        double glow = Math.pow(torch / 15.0, 3);
        double shade = (this == ARENA ? 0.58 + 0.42 * sky / 15 : 1) * (1 - glow);
        int red = (int) (shade * (light >> 16) + 255 * glow);
        int green = (int) (shade * (light >> 8 & 255) + 225 * glow);
        int blue = (int) (shade * (light & 255) + 195 * glow);
        return 0xFF000000 | blue << 16 | green << 8 | red;
    }

    private void build(ServerLevel level, BlockPos origin) {
        int radius = this == ARENA ? 52 : this == PLAIN ? 41 : 26;
        if (!level.isInWorldBounds(origin.offset(-radius, -2, -radius))
                || !level.isInWorldBounds(origin.offset(radius, 36, radius))) {
            throw new IllegalArgumentException("No room for film set at " + origin);
        }
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                BlockPos at = origin.offset(x, 0, z);
                double r = Math.hypot(x, z);
                double angle = Math.atan2(z, x);
                switch (this) {
                    case ARENA -> arena(level, at, r, angle);
                    case PLAIN -> plain(level, at, x, z, r);
                    case CAVE -> cave(level, at, x, z, r);
                    default -> throw new IllegalStateException();
                }
            }
        }
    }

    private static void put(ServerLevel level, BlockPos at, Block block) {
        level.setBlock(
                at, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void arena(ServerLevel level, BlockPos at, double r, double angle) {
        int ring = (int) Math.round(r);
        double spoke = Math.abs(Math.IEEEremainder(angle, Math.PI / 14)) * r;
        Block tile =
                switch (ring) {
                    case 0 -> Blocks.OBSIDIAN;
                    case 1, 2, 3, 13, 14, 26, 32 -> Blocks.STONE_BRICKS;
                    case 4, 15 -> Blocks.POLISHED_DIORITE;
                    case 6, 16, 25, 33 -> Blocks.CHISELED_TUFF;
                    case 11 -> Blocks.CHISELED_STONE_BRICKS;
                    case 12 -> Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA;
                    case 27, 28, 29, 30, 31 ->
                            Math.abs(spoke - (ring - 27)) < 1.1
                                    ? Blocks.DIORITE
                                    : Blocks.POLISHED_ANDESITE;
                    case 34, 35, 36, 37, 38 -> Blocks.SEA_LANTERN;
                    default -> Blocks.COBBLESTONE;
                };
        if (r < 40) {
            put(level, at.below(), tile);
            if (r > 16 && spoke < 0.53) {
                put(level, at, Blocks.COBBLESTONE_SLAB);
            }
        }
        if (r > 43 && r < 46) {
            for (int h = -2; h < 5; h++) {
                put(level, at.above(h), h == 4 ? Blocks.DEEPSLATE_TILES : Blocks.DEEPSLATE_BRICKS);
            }
        }
        int index = (int) Math.round(angle * 20 / Math.PI);
        boolean broken = index % 2 != 0;
        double radial = r - (broken ? 49 : 44);
        double tangent = r * (angle - index * Math.PI / 20);
        double d = Math.hypot(radial, tangent);
        if (d > 2.6) {
            return;
        }
        int top = broken ? 7 + Math.floorMod(index * 11, 7) + (int) tangent : 32;
        for (int h = 0; h <= top; h++) {
            boolean lip = h < 6 || (!broken && h >= top - 1);
            if (d < (broken ? 1.25 : lip ? 2.6 : 1.85)) {
                put(
                        level,
                        at.above(h),
                        lip ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES);
            }
        }
    }

    private static void plain(ServerLevel level, BlockPos at, int x, int z, double r) {
        double ridge = Math.sin(x * 0.24 + z * 0.1) + Math.cos(z * 0.35 - x * 0.12);
        int height = (int) Math.max(0, (r - 7) * 0.23 + ridge * Math.min(1, r / 8));
        if (x >= 1 && x <= 3 && z >= 0 && z <= 3) {
            height = -1;
        }
        if (x > 11 && z > -9 && z < 11) {
            height += (int) Math.max(0, Math.min(9, 23 - Math.hypot(x - 21, z) * 2.6));
        }
        boolean rock =
                Math.hypot(x + 10, z - 4) < 5 + ridge || Math.hypot(x - 6, z + 9) < 3 + ridge;
        for (int h = -2; h < height; h++) {
            put(
                    level,
                    at.above(h),
                    rock || h < height - 4
                            ? Blocks.STONE
                            : h == height - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
        }
        if (!rock && r > 4 && Math.floorMod(x * 79 + z * 19 + x * z, 17) == 0) {
            put(level, at.above(height), Blocks.SHORT_GRASS);
        }
    }

    private static void cave(ServerLevel level, BlockPos at, int x, int z, double r) {
        double ridge = Math.sin(x * 0.6) + Math.cos(z * 0.45) + Math.sin((x + z) * 0.31);
        int height = (int) Math.max(0, (r - 4) * 0.34 + ridge * Math.min(1, r / 10));
        int roof = (int) (12 + ridge * 1.4);
        if (r + ridge > 20) {
            height = roof;
        }
        put(level, at.above(roof), Blocks.NETHERRACK);
        for (int h = -1; h < height; h++) {
            put(level, at.above(h), Blocks.NETHERRACK);
        }
        if (r > 6 && height < roof && Math.floorMod(x * 91 + z * 17 + x * z, 157) == 0) {
            put(level, at.above(height - 1), Blocks.MAGMA_BLOCK);
        }
    }
}
