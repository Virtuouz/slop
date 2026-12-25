package io.github.virtuouz.slop.core.api.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Condition;
import io.github.virtuouz.slop.core.api.gear.effect.PriceType;
import io.github.virtuouz.slop.core.api.gear.effect.Prices;
import io.github.virtuouz.slop.core.api.gear.effect.Trigger;
import io.github.virtuouz.slop.core.impl.gear.EffectTypes;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * An effect: {@code data/<pack>/slop_weapons/effect/<name>.json}. Either it has a trigger and
 * actions, or it is a stat boost with an attribute, or it makes its weapon one-handed.
 *
 * <p>{@code price} and {@code share} are left out together: the effect is then {@link #free()}.
 *
 * @param requires a mod without which it isn't rolled and sleeps
 * @param types a tag of weapon types it fits, with {@code #}; without one it fits all
 * @param maximum the most strength; points above it stay with the damage
 * @param cooldown seconds between two times it acts for one player
 * @param otherWeapons how much of its strength it has on other mods' and vanilla weapons, next to
 *     what the config gives all effects there. One that makes a weapon one-handed can't be halved:
 *     there this says how often it rolls instead
 * @param oneHanded whether its weapon can be held in one hand. Only two-handed weapons roll it, and
 *     only with Slop Combat
 */
public record EffectData(
        Optional<Trigger> trigger,
        double chance,
        List<Condition> conditions,
        List<Action> actions,
        Optional<ResourceLocation> attribute,
        Optional<AttributeModifier.Operation> operation,
        PriceType price,
        Share share,
        Optional<Double> maximum,
        double cooldown,
        Optional<String> types,
        int weight,
        Optional<String> requires,
        double otherWeapons,
        boolean oneHanded,
        List<GearSlot> slots) {
    /** The part of the budget it takes, rolled between the two. */
    public record Share(double min, double max) {
        static final Codec<Share> CODEC =
                Codec.DOUBLE
                        .listOf(2, 2)
                        .comapFlatMap(
                                list -> {
                                    double min = list.get(0);
                                    double max = list.get(1);
                                    return min >= 0 && min <= max && max <= 0.9
                                            ? DataResult.success(new Share(min, max))
                                            : DataResult.error(() ->
                                                    "share: must be [least, most] from 0 to 0.9,"
                                                            + " but is "
                                                            + list);
                                },
                                share -> List.of(share.min, share.max));

        private static final Share NONE = new Share(0, 0);
    }

    /**
     * Whether it is never rolled and costs nothing: a passive or a spell that comes with something
     * else, which also says how strong it is. On several pieces only the strongest counts.
     */
    public boolean free() {
        return price == Prices.FREE;
    }

    /** The tag without its {@code #}. */
    public Optional<ResourceLocation> typeTag() {
        return types.map(tag -> ResourceLocation.parse(tag.substring(1)));
    }

    private static final Codec<ResourceLocation> ATTRIBUTE =
            ResourceLocation.CODEC.validate(id ->
                    BuiltInRegistries.ATTRIBUTE.containsKey(id)
                            ? DataResult.success(id)
                            : DataResult.error(() -> "attribute: there is no " + id));

    private static final Codec<String> TAG =
            Codec.STRING.validate(text ->
                    text.startsWith("#") && ResourceLocation.tryParse(text.substring(1)) != null
                            ? DataResult.success(text)
                            : DataResult.error(() -> "types: not a weapon type tag: " + text));

    private static final Codec<EffectData> FIELDS =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    EffectTypes.TRIGGERS
                                            .codec()
                                            .optionalFieldOf("trigger")
                                            .forGetter(EffectData::trigger),
                                    DataCodecs.number("chance", 0, 1)
                                            .optionalFieldOf("chance", 1.0)
                                            .forGetter(EffectData::chance),
                                    EffectTypes.CONDITIONS
                                            .codec()
                                            .listOf()
                                            .optionalFieldOf("conditions", List.of())
                                            .forGetter(EffectData::conditions),
                                    EffectTypes.ACTIONS
                                            .codec()
                                            .listOf()
                                            .optionalFieldOf("actions", List.of())
                                            .forGetter(EffectData::actions),
                                    ATTRIBUTE
                                            .optionalFieldOf("attribute")
                                            .forGetter(EffectData::attribute),
                                    AttributeModifier.Operation.CODEC
                                            .optionalFieldOf("operation")
                                            .forGetter(EffectData::operation),
                                    EffectTypes.PRICES
                                            .codec()
                                            .optionalFieldOf("price")
                                            .forGetter(effect ->
                                                    effect.free()
                                                            ? Optional.empty()
                                                            : Optional.of(effect.price)),
                                    Share.CODEC
                                            .optionalFieldOf("share")
                                            .forGetter(effect ->
                                                    effect.free()
                                                            ? Optional.empty()
                                                            : Optional.of(effect.share)),
                                    DataCodecs.number("maximum", 0, 1_000_000)
                                            .optionalFieldOf("maximum")
                                            .forGetter(EffectData::maximum),
                                    DataCodecs.number("cooldown", 0, 3600)
                                            .optionalFieldOf("cooldown", 0.0)
                                            .forGetter(EffectData::cooldown),
                                    TAG.optionalFieldOf("types").forGetter(EffectData::types),
                                    Codec.intRange(0, 1_000_000)
                                            .optionalFieldOf("weight", 10)
                                            .forGetter(EffectData::weight),
                                    Codec.STRING
                                            .optionalFieldOf("requires")
                                            .forGetter(EffectData::requires),
                                    DataCodecs.number("other_weapons", 0, 4)
                                            .optionalFieldOf("other_weapons", 1.0)
                                            .forGetter(EffectData::otherWeapons),
                                    Codec.BOOL
                                            .optionalFieldOf("one_handed", false)
                                            .forGetter(EffectData::oneHanded),
                                    GearSlot.CODEC
                                            .listOf(1, 8)
                                            .optionalFieldOf("slots", List.of(GearSlot.WEAPON))
                                            .forGetter(EffectData::slots))
                            .apply(i, EffectData::read));

    public static final Codec<EffectData> CODEC =
            DataCodecs.strict(
                    FIELDS.validate(EffectData::check),
                    "trigger",
                    "chance",
                    "conditions",
                    "actions",
                    "attribute",
                    "operation",
                    "price",
                    "share",
                    "maximum",
                    "cooldown",
                    "types",
                    "weight",
                    "requires",
                    "other_weapons",
                    "one_handed",
                    "slots");

    private static EffectData read(
            Optional<Trigger> trigger,
            double chance,
            List<Condition> conditions,
            List<Action> actions,
            Optional<ResourceLocation> attribute,
            Optional<AttributeModifier.Operation> operation,
            Optional<PriceType> price,
            Optional<Share> share,
            Optional<Double> maximum,
            double cooldown,
            Optional<String> types,
            int weight,
            Optional<String> requires,
            double otherWeapons,
            boolean oneHanded,
            List<GearSlot> slots) {
        return new EffectData(
                trigger,
                chance,
                conditions,
                actions,
                attribute,
                operation,
                price.orElse(Prices.FREE),
                // One without the other keeps the odd value, which check() finds.
                share.orElse(price.isPresent() ? null : Share.NONE),
                maximum,
                cooldown,
                types,
                price.isPresent() ? weight : 0,
                requires,
                otherWeapons,
                oneHanded,
                slots);
    }

    private static DataResult<EffectData> check(EffectData effect) {
        if (effect.share == null) {
            return DataResult.error(() -> "share: missing next to price");
        }
        if (effect.free() && effect.share != Share.NONE) {
            return DataResult.error(() -> "price: missing next to share");
        }
        if (effect.oneHanded) {
            if (effect.trigger.isPresent()
                    || !effect.actions.isEmpty()
                    || effect.attribute.isPresent()) {
                return DataResult.error(
                        () -> "one_handed: such an effect has nothing else that it does");
            }
        } else if (effect.attribute.isPresent()) {
            if (effect.operation.isEmpty()) {
                return DataResult.error(() -> "operation: missing for a stat boost");
            }
            if (effect.trigger.isPresent() || !effect.actions.isEmpty()) {
                return DataResult.error(
                        () -> "attribute: a stat boost has no trigger and no actions");
            }
        } else if (effect.trigger.isEmpty() || effect.actions.isEmpty()) {
            return DataResult.error(() -> "trigger and actions, or attribute: missing");
        }
        return DataResult.success(effect);
    }
}
