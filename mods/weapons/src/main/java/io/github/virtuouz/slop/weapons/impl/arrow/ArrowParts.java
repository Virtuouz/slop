package io.github.virtuouz.slop.weapons.impl.arrow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;

/** Only IDs travel with a stack. A missing pack can come back with different numbers. */
public record ArrowParts(
        ResourceLocation head, ResourceLocation material, Optional<ResourceLocation> shaft) {
    public static final Codec<ArrowParts> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .fieldOf("head")
                                            .forGetter(ArrowParts::head),
                                    ResourceLocation.CODEC
                                            .fieldOf("material")
                                            .forGetter(ArrowParts::material),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("shaft")
                                            .forGetter(ArrowParts::shaft))
                            .apply(i, ArrowParts::new));

    public record Shaft(ResourceLocation item, int lessDrop, int lessDamage) {
        public static final Codec<Shaft> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC
                                                .fieldOf("item")
                                                .forGetter(Shaft::item),
                                        Codec.intRange(0, 100)
                                                .optionalFieldOf("less_drop", 0)
                                                .forGetter(Shaft::lessDrop),
                                        Codec.intRange(0, 100)
                                                .optionalFieldOf("less_damage", 0)
                                                .forGetter(Shaft::lessDamage))
                                .apply(i, Shaft::new));
    }

    /** Percentages and ticks at full draw. */
    public record Effect(double level, int damage, int slow, int ticks) {
        private static final Codec<Effect> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.doubleRange(0, 100)
                                                .fieldOf("level")
                                                .forGetter(Effect::level),
                                        Codec.intRange(0, 100)
                                                .optionalFieldOf("damage", 0)
                                                .forGetter(Effect::damage),
                                        Codec.intRange(0, 100)
                                                .optionalFieldOf("slow", 0)
                                                .forGetter(Effect::slow),
                                        Codec.intRange(0, 1200)
                                                .optionalFieldOf("ticks", 0)
                                                .forGetter(Effect::ticks))
                                .apply(i, Effect::new));

        public int bossTicks() {
            return ticks / 2;
        }
    }

    public record Head(List<Effect> tiers) {
        public static final Codec<Head> CODEC =
                Effect.CODEC.listOf(1, 64).fieldOf("tiers").xmap(Head::new, Head::tiers).codec();

        private Effect at(double level) {
            Comparator<Effect> byLevel = Comparator.comparingDouble(Effect::level);
            return tiers.stream()
                    .filter(t -> t.level <= level)
                    .max(byLevel)
                    .orElseGet(() -> tiers.stream().min(byLevel).orElseThrow());
        }
    }

    public Optional<Effect> effect(HolderLookup.Provider registries) {
        return WeaponRegistries.get(registries, WeaponRegistries.ARROW_HEADS, head)
                .flatMap(shape ->
                        WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, material)
                                .map(m -> shape.at(m.level())));
    }
}
