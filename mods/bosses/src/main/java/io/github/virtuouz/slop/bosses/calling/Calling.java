package io.github.virtuouz.slop.bosses.calling;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * One way to call a boss, from {@code data/<namespace>/slop_calling/<name>.json}.
 *
 * @param boss who comes. Its code has to know of it: see {@link Callings#register}
 * @param item what calls it, which has to be a {@link CallingItem}
 * @param liesAt the column where the item lies when it comes back, in the place's dimension
 * @param scene what is played when the boss comes
 * @param firstScene the same in a world it has never come to, or empty for no difference
 * @param confirmSeconds how long after the first use a second one calls
 * @param warnedWithin how far from {@code liesAt} everyone is warned, in blocks
 */
public record Calling(
        ResourceLocation boss,
        Item item,
        Place place,
        LiesAt liesAt,
        ResourceLocation scene,
        Optional<ResourceLocation> firstScene,
        double confirmSeconds,
        double warnedWithin) {
    /** The blocks that answer to the item, both corners included. */
    public record Place(ResourceKey<Level> dimension, List<Block> blocks, Vec3i from, Vec3i to) {
        static final Codec<Place> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceKey.codec(Registries.DIMENSION)
                                                .fieldOf("dimension")
                                                .forGetter(Place::dimension),
                                        BuiltInRegistries.BLOCK
                                                .byNameCodec()
                                                .listOf(1, 64)
                                                .fieldOf("blocks")
                                                .forGetter(Place::blocks),
                                        Vec3i.CODEC.fieldOf("from").forGetter(Place::from),
                                        Vec3i.CODEC.fieldOf("to").forGetter(Place::to))
                                .apply(i, Place::new));

        public boolean contains(Level level, BlockPos pos) {
            return level.dimension() == dimension
                    && pos.getX() >= from.getX()
                    && pos.getX() <= to.getX()
                    && pos.getY() >= from.getY()
                    && pos.getY() <= to.getY()
                    && pos.getZ() >= from.getZ()
                    && pos.getZ() <= to.getZ()
                    && blocks.contains(level.getBlockState(pos).getBlock());
        }
    }

    /** A column of blocks. */
    public record LiesAt(int x, int z) {
        static final Codec<LiesAt> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.INT.fieldOf("x").forGetter(LiesAt::x),
                                        Codec.INT.fieldOf("z").forGetter(LiesAt::z))
                                .apply(i, LiesAt::new));
    }

    static final Codec<Calling> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC.fieldOf("boss").forGetter(Calling::boss),
                                    BuiltInRegistries.ITEM
                                            .byNameCodec()
                                            .fieldOf("item")
                                            .forGetter(Calling::item),
                                    Place.CODEC.fieldOf("place").forGetter(Calling::place),
                                    LiesAt.CODEC.fieldOf("lies_at").forGetter(Calling::liesAt),
                                    ResourceLocation.CODEC
                                            .fieldOf("scene")
                                            .forGetter(Calling::scene),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("first_scene")
                                            .forGetter(Calling::firstScene),
                                    Codec.doubleRange(2, 120)
                                            .optionalFieldOf("confirm_seconds", 10.0)
                                            .forGetter(Calling::confirmSeconds),
                                    Codec.doubleRange(0, 1024)
                                            .optionalFieldOf("warned_within", 192.0)
                                            .forGetter(Calling::warnedWithin))
                            .apply(i, Calling::new));
}
