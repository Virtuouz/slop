package io.github.virtuouz.slop.core.api.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.impl.gear.GemTypes;
import java.util.List;
import net.minecraft.network.chat.TextColor;

/**
 * A gem: {@code data/<pack>/slop_weapons/gem/<name>.json}.
 *
 * @param color of its name
 * @param weight how often loot picks it, against the other gems
 * @param model which of the gem item's looks it has, 0 for a plain stone
 */
public record GemData(
        GemBehavior behavior, TextColor color, int weight, int model, List<GearSlot> slots) {
    public static final Codec<GemData> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            GemTypes.BEHAVIORS
                                                    .codec()
                                                    .fieldOf("behavior")
                                                    .forGetter(GemData::behavior),
                                            TextColor.CODEC
                                                    .fieldOf("color")
                                                    .forGetter(GemData::color),
                                            Codec.intRange(0, 1_000_000)
                                                    .optionalFieldOf("weight", 10)
                                                    .forGetter(GemData::weight),
                                            Codec.intRange(0, 99)
                                                    .optionalFieldOf("model", 0)
                                                    .forGetter(GemData::model),
                                            GearSlot.CODEC
                                                    .listOf(1, GearSlot.values().length)
                                                    .optionalFieldOf(
                                                            "slots", List.of(GearSlot.WEAPON))
                                                    .forGetter(GemData::slots))
                                    .apply(i, GemData::new)),
                    "behavior",
                    "color",
                    "weight",
                    "model",
                    "slots");
}
