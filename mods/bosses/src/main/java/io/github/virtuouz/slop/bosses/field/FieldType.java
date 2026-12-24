package io.github.virtuouz.slop.bosses.field;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * What a force field does, from {@code data/<namespace>/force_field/<name>.json}.
 *
 * @param duration how many ticks it lasts, unless whoever places it says otherwise
 * @param zones innermost first: the first one a place is in counts there
 * @param affects entity types and {@code #tags} of them that it moves
 * @param escapes what sets a held player free
 * @param cover blocks that weaken it for whoever is behind them
 */
public record FieldType(
        int duration,
        List<Zone> zones,
        List<ExtraCodecs.TagOrElementLocation> affects,
        List<Escape> escapes,
        Optional<Cover> cover) {

    /** How a zone's distance from the center is measured. */
    public enum Shape implements StringRepresentable {
        SPHERE,
        /** Sideways only, however high above or below, as far as the whole field reaches. */
        COLUMN;

        static final Codec<Shape> CODEC = StringRepresentable.fromEnum(Shape::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * A point of a strength curve: at this distance the field carries this far in a tick. Between
     * two points it changes evenly, outside them it stays as at the nearest.
     */
    public record Point(double distance, double speed) {
        static final Codec<Point> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.doubleRange(0, 1024)
                                                .fieldOf("distance")
                                                .forGetter(Point::distance),
                                        Codec.doubleRange(-4, 4)
                                                .fieldOf("speed")
                                                .forGetter(Point::speed))
                                .apply(i, Point::new));
    }

    /**
     * @param radius how far out it reaches
     * @param strength how fast it carries toward the center, or along {@code direction}
     * @param swirl how fast it carries around the center, in blocks a tick
     * @param control how much of their own movement someone keeps: 1 all, 0 none. With 0 the ground
     *     is taken away, and a player stays held until something of {@code escapes} frees them
     * @param flat it only carries sideways
     * @param direction carries this way instead of toward the center, such as wind
     * @param kills whoever is here dies, with this kind of damage
     */
    public record Zone(
            double radius,
            Shape shape,
            List<Point> strength,
            double swirl,
            double control,
            boolean flat,
            Optional<Vec3> direction,
            Optional<ResourceKey<DamageType>> kills) {
        static final Codec<Zone> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.doubleRange(0, 256)
                                                .fieldOf("radius")
                                                .forGetter(Zone::radius),
                                        Shape.CODEC
                                                .optionalFieldOf("shape", Shape.SPHERE)
                                                .forGetter(Zone::shape),
                                        Point.CODEC
                                                .listOf(1, 16)
                                                .fieldOf("strength")
                                                .forGetter(Zone::strength),
                                        Codec.doubleRange(-1, 1)
                                                .optionalFieldOf("swirl", 0.0)
                                                .forGetter(Zone::swirl),
                                        Codec.doubleRange(0, 1)
                                                .optionalFieldOf("control", 1.0)
                                                .forGetter(Zone::control),
                                        Codec.BOOL
                                                .optionalFieldOf("flat", false)
                                                .forGetter(Zone::flat),
                                        Vec3.CODEC
                                                .optionalFieldOf("direction")
                                                .forGetter(Zone::direction),
                                        ResourceKey.codec(Registries.DAMAGE_TYPE)
                                                .optionalFieldOf("kills")
                                                .forGetter(Zone::kills))
                                .apply(i, Zone::new));

        /** Whether it takes the ground away. */
        public boolean holds() {
            return control <= 0;
        }

        /** The strength at this distance. */
        public double at(double distance) {
            Point before = strength.getFirst();
            for (Point point : strength) {
                if (distance <= point.distance()) {
                    double span = point.distance() - before.distance();
                    return span <= 0
                            ? point.speed()
                            : before.speed()
                                    + (point.speed() - before.speed())
                                            * (distance - before.distance())
                                            / span;
                }
                before = point;
            }
            return before.speed();
        }
    }

    /** What can set a held player free. */
    public enum Way implements StringRepresentable {
        ENDER_PEARL,
        CHORUS_FRUIT,
        /** A dash, such as Slop Combat's roll. */
        DASH,
        /** Damage to whatever the field belongs to, by anyone, since the player was taken. */
        DAMAGE,
        /** Having been held long enough. */
        TIME;

        static final Codec<Way> CODEC = StringRepresentable.fromEnum(Way::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * @param freeTicks for so long after it, no holding zone of the field takes the player
     * @param needs the damage, or the ticks held, for {@link Way#DAMAGE} and {@link Way#TIME}
     */
    public record Escape(Way by, int freeTicks, double needs) {
        static final Codec<Escape> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Way.CODEC.fieldOf("by").forGetter(Escape::by),
                                        Codec.intRange(1, 72000)
                                                .fieldOf("free_ticks")
                                                .forGetter(Escape::freeTicks),
                                        Codec.doubleRange(0, 1_000_000)
                                                .optionalFieldOf("needs", 0.0)
                                                .forGetter(Escape::needs))
                                .apply(i, Escape::new));
    }

    /**
     * @param blocks a block of this tag between someone and the center covers them
     * @param strength how much of the field's strength is left behind cover
     */
    public record Cover(TagKey<Block> blocks, double strength) {
        static final Codec<Cover> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        TagKey.hashedCodec(Registries.BLOCK)
                                                .fieldOf("blocks")
                                                .forGetter(Cover::blocks),
                                        Codec.doubleRange(0, 1)
                                                .fieldOf("strength")
                                                .forGetter(Cover::strength))
                                .apply(i, Cover::new));
    }

    private static final List<ExtraCodecs.TagOrElementLocation> PLAYERS =
            List.of(
                    new ExtraCodecs.TagOrElementLocation(
                            ResourceLocation.withDefaultNamespace("player"), false));

    public static final Codec<FieldType> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.intRange(1, 72000)
                                            .fieldOf("duration_ticks")
                                            .forGetter(FieldType::duration),
                                    Zone.CODEC
                                            .listOf(1, 8)
                                            .fieldOf("zones")
                                            .forGetter(FieldType::zones),
                                    ExtraCodecs.TAG_OR_ELEMENT_ID
                                            .listOf()
                                            .optionalFieldOf("affects", PLAYERS)
                                            .forGetter(FieldType::affects),
                                    Escape.CODEC
                                            .listOf()
                                            .optionalFieldOf("escapes", List.of())
                                            .forGetter(FieldType::escapes),
                                    Cover.CODEC
                                            .optionalFieldOf("cover")
                                            .forGetter(FieldType::cover))
                            .apply(i, FieldType::new));

    /** How far from its center it does anything. */
    public double range() {
        return zones.stream().mapToDouble(Zone::radius).max().orElse(0);
    }

    public boolean affects(EntityType<?> type) {
        for (ExtraCodecs.TagOrElementLocation entry : affects) {
            if (entry.tag()
                    ? type.is(TagKey.create(Registries.ENTITY_TYPE, entry.id()))
                    : BuiltInRegistries.ENTITY_TYPE.getKey(type).equals(entry.id())) {
                return true;
            }
        }
        return false;
    }

    public Optional<Escape> escape(Way way) {
        return escapes.stream().filter(escape -> escape.by() == way).findFirst();
    }
}
