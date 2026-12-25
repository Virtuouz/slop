package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import net.minecraft.util.StringRepresentable;

/**
 * A blade or handle: {@code data/<pack>/slop_weapons/part/<name>.json}.
 *
 * @param share of the budget that the part costs
 * @param reach added to the player's reach
 */
public record Part(Slot slot, double speedFactor, double reach, double share, int weight) {
    public enum Slot implements StringRepresentable {
        BLADE("blade"),
        HANDLE("handle");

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
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            StringRepresentable.fromEnum(Slot::values)
                                                    .fieldOf("slot")
                                                    .forGetter(Part::slot),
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
                                                    .forGetter(Part::weight))
                                    .apply(i, Part::new)),
                    "slot",
                    "speed_factor",
                    "reach",
                    "share",
                    "weight");
}
