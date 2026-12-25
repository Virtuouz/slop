package io.github.virtuouz.slop.bosses.beam;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.block.Block;

/**
 * A kind of beam, as its file {@code data/<namespace>/slop_beam/<name>.json} says it.
 *
 * @param radius of the full column: what is hit and what is drawn
 * @param length from its start, in blocks; for a beam out of the sky from what it aims at, onward
 * @param sourceRadius for a beam that comes out of an opening, such as a face: how wide it and its
 *     light are there, only as they are drawn. It widens to the full radius over two radii of its
 *     way. Without it the light at the start is as large as the column asks for.
 * @param colors what it and its flames are drawn in
 */
public record BeamDefinition(
        double radius,
        double length,
        Timing timing,
        Effect effect,
        Sounds sounds,
        Optional<Double> sourceRadius,
        Colors colors) {

    public BeamDefinition(
            double radius, double length, Timing timing, Effect effect, Sounds sounds) {
        this(radius, length, timing, effect, sounds, Optional.empty(), Colors.BLUE);
    }

    /** How long each phase lasts, in seconds. */
    public record Timing(
            double charge,
            double silence,
            double line,
            double column,
            double fade,
            double fireDelay,
            double fire) {
        static final MapCodec<Timing> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        seconds("charge_seconds", 7).forGetter(Timing::charge),
                                        seconds("silence_seconds", 1).forGetter(Timing::silence),
                                        seconds("line_seconds", 0.75).forGetter(Timing::line),
                                        seconds("column_seconds", 5).forGetter(Timing::column),
                                        seconds("fade_seconds", 1.5).forGetter(Timing::fade),
                                        seconds("fire_delay_seconds", 1)
                                                .forGetter(Timing::fireDelay),
                                        seconds("fire_seconds", 6).forGetter(Timing::fire))
                                .apply(i, Timing::new));

        private static MapCodec<Double> seconds(String name, double usual) {
            return Codec.doubleRange(0, 120).optionalFieldOf(name, usual);
        }
    }

    /** Pink and white are in both, as is the warning on the ground. */
    public enum Colors implements StringRepresentable {
        /** With blue around it and in its flames. */
        BLUE,
        /** Violet around it, with gold in it and in its flames. */
        GOLD;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** What it does to blocks. Clearing an arena is another part's work: see {@code onSweep}. */
    public enum Blocks implements StringRepresentable {
        NONE,
        FIRE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * @param kill whoever is hit dies, whatever they wear
     * @param damage what a hit is worth otherwise
     * @param burnSeconds how long who walks into its fire burns
     * @param cover blocks that shelter from it; without it nothing does
     */
    public record Effect(
            boolean kill,
            float damage,
            double knockback,
            double burnSeconds,
            Blocks blocks,
            Optional<TagKey<Block>> cover,
            ResourceKey<DamageType> damageType) {
        static final MapCodec<Effect> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Codec.BOOL
                                                .optionalFieldOf("kill", true)
                                                .forGetter(Effect::kill),
                                        Codec.floatRange(0, 1_000_000)
                                                .optionalFieldOf("damage", 40F)
                                                .forGetter(Effect::damage),
                                        Codec.doubleRange(0, 16)
                                                .optionalFieldOf("knockback", 0.0)
                                                .forGetter(Effect::knockback),
                                        Codec.doubleRange(0, 60)
                                                .optionalFieldOf("burn_seconds", 3.0)
                                                .forGetter(Effect::burnSeconds),
                                        StringRepresentable.fromEnum(Blocks::values)
                                                .optionalFieldOf("blocks", Blocks.NONE)
                                                .forGetter(Effect::blocks),
                                        TagKey.codec(Registries.BLOCK)
                                                .optionalFieldOf("cover")
                                                .forGetter(Effect::cover),
                                        ResourceKey.codec(Registries.DAMAGE_TYPE)
                                                .optionalFieldOf("damage_type", GREAT_BEAM)
                                                .forGetter(Effect::damageType))
                                .apply(i, Effect::new));
    }

    /** Named places for the sounds, filled with the game's own for now. */
    public record Sounds(ResourceLocation charge, ResourceLocation line, ResourceLocation column) {
        static final MapCodec<Sounds> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        sound("charge_sound", "entity.warden.sonic_charge")
                                                .forGetter(Sounds::charge),
                                        sound("line_sound", "block.end_portal.spawn")
                                                .forGetter(Sounds::line),
                                        sound("column_sound", "entity.warden.sonic_boom")
                                                .forGetter(Sounds::column))
                                .apply(i, Sounds::new));

        private static MapCodec<ResourceLocation> sound(String name, String usual) {
            return ResourceLocation.CODEC.optionalFieldOf(
                    name, ResourceLocation.withDefaultNamespace(usual));
        }
    }

    public static final ResourceKey<DamageType> GREAT_BEAM =
            ResourceKey.create(Registries.DAMAGE_TYPE, SlopBosses.id("great_beam"));

    public static final Codec<BeamDefinition> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.doubleRange(0.5, 48)
                                            .optionalFieldOf("radius", 6.0)
                                            .forGetter(BeamDefinition::radius),
                                    Codec.doubleRange(8, 256)
                                            .optionalFieldOf("length", 128.0)
                                            .forGetter(BeamDefinition::length),
                                    Timing.CODEC.forGetter(BeamDefinition::timing),
                                    Effect.CODEC.forGetter(BeamDefinition::effect),
                                    Sounds.CODEC.forGetter(BeamDefinition::sounds),
                                    Codec.doubleRange(0.1, 16)
                                            .optionalFieldOf("source_radius")
                                            .forGetter(BeamDefinition::sourceRadius),
                                    StringRepresentable.fromEnum(Colors::values)
                                            .optionalFieldOf("colors", Colors.BLUE)
                                            .forGetter(BeamDefinition::colors))
                            .apply(i, BeamDefinition::new));
}
