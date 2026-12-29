package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/**
 * A blade or handle: {@code data/<pack>/slop_weapons/part/<name>.json}.
 *
 * @param headClass a blade's {@link HeadClass}. A part of an older pack has none, see {@link Kinds}
 * @param length a handle's {@link HandleLength}, the same
 * @param share of the budget that the part costs
 * @param reach added to the player's reach
 * @param bow how limbs shoot, or empty for those of a plain short bow
 * @param effect a free effect that every weapon with this part has
 */
public record Part(
        Slot slot,
        Optional<ResourceLocation> headClass,
        Optional<ResourceLocation> length,
        double speedFactor,
        double reach,
        double share,
        int weight,
        boolean foundOnly,
        Optional<Limbs> bow,
        Optional<ResourceLocation> effect) {
    public enum Slot implements StringRepresentable {
        BLADE("blade"),
        HANDLE("handle"),
        LIMBS("limbs"),
        GRIP("grip");

        public boolean core() {
            return this == BLADE || this == LIMBS;
        }

        private final String name;

        Slot(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    static final Codec<Part> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.<Part>create(i ->
                                    i.group(
                                                    StringRepresentable.fromEnum(Slot::values)
                                                            .fieldOf("slot")
                                                            .forGetter(Part::slot),
                                                    ResourceLocation.CODEC
                                                            .optionalFieldOf("class")
                                                            .forGetter(Part::headClass),
                                                    ResourceLocation.CODEC
                                                            .optionalFieldOf("length")
                                                            .forGetter(Part::length),
                                                    DataCodecs.number("speed_factor", 0.01, 100)
                                                            .optionalFieldOf("speed_factor", 1.0)
                                                            .forGetter(Part::speedFactor),
                                                    DataCodecs.number("reach", 0, 16)
                                                            .optionalFieldOf("reach", 0.0)
                                                            .forGetter(Part::reach),
                                                    DataCodecs.number("share", 0, 0.9)
                                                            .optionalFieldOf("share", 0.0)
                                                            .forGetter(Part::share),
                                                    Codec.intRange(0, 1_000_000)
                                                            .optionalFieldOf("weight", 10)
                                                            .forGetter(Part::weight),
                                                    Codec.BOOL
                                                            .optionalFieldOf("found_only", false)
                                                            .forGetter(Part::foundOnly),
                                                    Limbs.CODEC
                                                            .optionalFieldOf("bow")
                                                            .forGetter(Part::bow),
                                                    ResourceLocation.CODEC
                                                            .optionalFieldOf("effect")
                                                            .forGetter(Part::effect))
                                            .apply(i, Part::new))
                            .validate(Part::check),
                    "slot",
                    "class",
                    "length",
                    "speed_factor",
                    "reach",
                    "share",
                    "weight",
                    "found_only",
                    "bow",
                    "effect");

    private static DataResult<Part> check(Part part) {
        return (part.slot.core() ? part.length : part.headClass).isPresent()
                ? DataResult.error(() -> "a blade has a class, a handle a length")
                : DataResult.success(part);
    }

    /** What decides which kinds it is for. */
    Optional<ResourceLocation> fits() {
        return slot.core() ? headClass : length;
    }
}
