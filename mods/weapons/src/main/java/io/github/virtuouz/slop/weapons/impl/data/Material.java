package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.MaterialFamily;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/**
 * What a part is made of: {@code data/<pack>/slop_weapons/material/<name>.json}. It sets level,
 * durability, looks, what repairs the weapon, what a new part takes, and what the weapon gains and
 * pays for it.
 *
 * @param items an item ID, or with {@code #} an item tag
 * @param family what it is like, such as {@link MaterialFamily#BONE}; packs may name their own
 * @param level the damage of a plain crafted sword of it; vanilla's iron does 6, netherite 8. Other
 *     kinds of weapon are as strong in their own way
 * @param light the color of the magic in its pictures, purple without one
 * @param swapCost how many of them the workbench takes for a part
 * @param weight how often it is rolled; one with 0 only comes from the workbench
 * @param trade what it gains and pays unlike the rest of its family
 * @param trait how it changes the way one plays: the ID of a file in {@code
 *     data/<pack>/slop_core/trait}
 */
public record Material(
        String items,
        ResourceLocation family,
        double level,
        int durability,
        TextColor color,
        Optional<TextColor> light,
        int swapCost,
        int weight,
        TradeData trade,
        Optional<ResourceLocation> trait) {
    /** Of a material that doesn't say, and of a weapon without one. */
    public static final double IRON_LEVEL = 6;

    public boolean repairs(ItemStack stack) {
        if (items.startsWith("#")) {
            return stack.is(
                    TagKey.create(Registries.ITEM, ResourceLocation.parse(items.substring(1))));
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.parse(items));
    }

    /** Whether only something special gives it, such as a boss, so that no mob carries it. */
    public boolean isSpecial() {
        return !items.startsWith("#")
                && Gear.isSpecial(
                        new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(items))));
    }

    /** Whether there is any item to repair it with. */
    public boolean hasItems() {
        if (items.startsWith("#")) {
            var tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(items.substring(1)));
            return BuiltInRegistries.ITEM.getTag(tag).map(found -> found.size() > 0).orElse(false);
        }
        return BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(items));
    }

    private static final Codec<String> ITEMS =
            Codec.STRING.validate(text ->
                    ResourceLocation.tryParse(text.startsWith("#") ? text.substring(1) : text)
                                    != null
                            ? DataResult.success(text)
                            : DataResult.error(() -> "items: not an item or item tag: " + text));

    static final Codec<Material> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            ITEMS.fieldOf("items").forGetter(Material::items),
                                            MaterialFamily.FIELD.forGetter(Material::family),
                                            DataCodecs.number("level", 0.1, 1000)
                                                    .optionalFieldOf("level", IRON_LEVEL)
                                                    .forGetter(Material::level),
                                            Codec.intRange(1, 1_000_000)
                                                    .fieldOf("durability")
                                                    .forGetter(Material::durability),
                                            TextColor.CODEC
                                                    .fieldOf("color")
                                                    .forGetter(Material::color),
                                            TextColor.CODEC
                                                    .optionalFieldOf("light")
                                                    .forGetter(Material::light),
                                            Codec.intRange(0, 64)
                                                    .optionalFieldOf("swap_cost", 4)
                                                    .forGetter(Material::swapCost),
                                            Codec.intRange(0, 1_000_000)
                                                    .optionalFieldOf("weight", 10)
                                                    .forGetter(Material::weight),
                                            TradeData.CODEC
                                                    .optionalFieldOf("trade", TradeData.NONE)
                                                    .forGetter(Material::trade),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("trait")
                                                    .forGetter(Material::trait))
                                    .apply(i, Material::new)),
                    "items",
                    "family",
                    "level",
                    "durability",
                    "color",
                    "light",
                    "swap_cost",
                    "weight",
                    "trade",
                    "trait");
}
