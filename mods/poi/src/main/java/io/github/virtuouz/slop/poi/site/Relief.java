package io.github.virtuouz.slop.poi.site;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The land around a large place before anything is built, coarsely: what {@link LargeSite}
 * measured, so that the land can be shaped chunk by chunk without looking at other chunks. All
 * positions are the plan's.
 *
 * @param rock what the land is made of
 * @param soil what lies on top where the sky is open
 * @param closed whether there is a roof of rock over the place, or could be
 * @param top the highest block that may be cut away
 * @param rim how many blocks out from the place the land is shaped, about
 * @param headroom free height that is kept above every building
 * @param step blocks between two measured columns
 * @param x of the first column, and so is {@code z}
 * @param columns how many there are along x
 * @param ground the first free y above the ground nearest to the place's floor, row by row along x,
 *     or {@link #NOTHING} or {@link #ROCK}
 */
public record Relief(
        BlockState rock,
        BlockState soil,
        boolean closed,
        int top,
        int rim,
        int headroom,
        int step,
        int x,
        int z,
        int columns,
        List<Integer> ground) {
    /** For a column without any ground below. */
    public static final int NOTHING = -400;

    /** For a column that is solid all the way up. */
    public static final int ROCK = 400;

    /** How far beyond the shaped land the rock is closed against fluids. */
    public static final int SEALED = 4;

    /** The furthest that land is shaped, whatever the rim. Chunks further out aren't asked. */
    public static final int WIDEST = 27;

    public static final Codec<Relief> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    BlockState.CODEC.fieldOf("rock").forGetter(Relief::rock),
                                    BlockState.CODEC.fieldOf("soil").forGetter(Relief::soil),
                                    Codec.BOOL.fieldOf("closed").forGetter(Relief::closed),
                                    Codec.INT.fieldOf("top").forGetter(Relief::top),
                                    Codec.INT.fieldOf("rim").forGetter(Relief::rim),
                                    Codec.INT.fieldOf("headroom").forGetter(Relief::headroom),
                                    Codec.INT.fieldOf("step").forGetter(Relief::step),
                                    Codec.INT.fieldOf("x").forGetter(Relief::x),
                                    Codec.INT.fieldOf("z").forGetter(Relief::z),
                                    Codec.INT.fieldOf("columns").forGetter(Relief::columns),
                                    Codec.INT.listOf().fieldOf("ground").forGetter(Relief::ground))
                            .apply(instance, Relief::new));

    public Relief {
        ground = List.copyOf(ground);
    }

    /** How far out from the place the land is shaped at most. */
    public static int widest(int rim, boolean closed) {
        double wide = rim * 1.35;
        return (int) Math.ceil(closed ? wide : Math.min(WIDEST, wide * 1.35));
    }

    /** The first free y above the ground at a column, between the measured ones. */
    public double groundAt(int atX, int atZ) {
        int rows = ground.size() / columns;
        double u = Math.max(0, Math.min(columns - 1, (atX - x) / (double) step));
        double v = Math.max(0, Math.min(rows - 1, (atZ - z) / (double) step));
        int i = Math.min((int) u, Math.max(0, columns - 2));
        int j = Math.min((int) v, Math.max(0, rows - 2));
        double a = at(i, j) * (1 - (u - i)) + at(i + 1, j) * (u - i);
        double b = at(i, j + 1) * (1 - (u - i)) + at(i + 1, j + 1) * (u - i);
        return a * (1 - (v - j)) + b * (v - j);
    }

    private int at(int i, int j) {
        int rows = ground.size() / columns;
        return ground.get(Math.min(j, rows - 1) * columns + Math.min(i, columns - 1));
    }
}
