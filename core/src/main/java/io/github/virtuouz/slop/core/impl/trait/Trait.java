package io.github.virtuouz.slop.core.impl.trait;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/**
 * How a metal changes the way one plays: {@code data/<pack>/slop_core/trait/<metal>.json}. Its gain
 * and its price are the texts {@code trait.<pack>.<metal>.gain} and {@code .price}. Armor may have
 * its own under {@code .armor.gain}, and either side under {@code .alone.gain} for a game without
 * Slop Combat. An empty text is no line.
 *
 * @param items items or, with {@code #}, item tags that are wholly of this metal. For those that no
 *     gear mod knows, such as tools
 * @param color of what shows its state
 */
public record Trait(List<String> items, TextColor color, Side weapon, Side armor) {
    private static final Codec<String> ITEM =
            Codec.STRING.validate(text ->
                    ResourceLocation.tryParse(text.startsWith("#") ? text.substring(1) : text)
                                    != null
                            ? DataResult.success(text)
                            : DataResult.error(() -> "items: not an item or item tag: " + text));

    /**
     * @param alone what it does instead while Slop Combat isn't there. Without it, the same
     */
    public record Side(Rule rule, Optional<Rule> alone) {
        static final Side NONE = new Side(Rule.NONE, Optional.empty());
        static final Codec<Side> CODEC =
                DataCodecs.strict(
                        RecordCodecBuilder.create(i ->
                                i.group(
                                                Rule.CODEC.fieldOf("rule").forGetter(Side::rule),
                                                Rule.CODEC
                                                        .optionalFieldOf("alone")
                                                        .forGetter(Side::alone))
                                        .apply(i, Side::new)),
                        "rule",
                        "alone");

        public Rule rule(boolean engine) {
            return engine ? rule : alone.orElse(rule);
        }
    }

    public static final Codec<Trait> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            ITEM.listOf()
                                                    .optionalFieldOf("items", List.of())
                                                    .forGetter(Trait::items),
                                            TextColor.CODEC
                                                    .fieldOf("color")
                                                    .forGetter(Trait::color),
                                            Side.CODEC
                                                    .optionalFieldOf("weapon", Side.NONE)
                                                    .forGetter(Trait::weapon),
                                            Side.CODEC
                                                    .optionalFieldOf("armor", Side.NONE)
                                                    .forGetter(Trait::armor))
                                    .apply(i, Trait::new)),
                    "items",
                    "color",
                    "weapon",
                    "armor");

    boolean isOf(ItemStack stack) {
        for (String item : items) {
            boolean fits =
                    item.startsWith("#")
                            ? stack.is(
                                    TagKey.create(
                                            Registries.ITEM,
                                            ResourceLocation.parse(item.substring(1))))
                            : BuiltInRegistries.ITEM
                                    .getKey(stack.getItem())
                                    .equals(ResourceLocation.parse(item));
            if (fits) {
                return true;
            }
        }
        return false;
    }
}
