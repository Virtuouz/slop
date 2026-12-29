package io.github.virtuouz.slop.core.api.unique;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** A durable base item without a gear mod's own parts or power curve. */
public record PlainUnique(
        ResourceLocation item,
        Component name,
        Optional<Component> lore,
        List<Double> strength,
        Map<ResourceLocation, Double> effects,
        Unique unique) {
    private static final String KEY = "slop_core:unique";
    private static final List<ResourceKey<Registry<Loaded<PlainUnique>>>> REGISTRIES =
            new ArrayList<>();

    /** Opt in once at startup, under the gear mod's namespace. */
    public static void register(ResourceLocation directory) {
        ResourceKey<Registry<Loaded<PlainUnique>>> registry =
                ResourceKey.createRegistryKey(directory);
        DynamicRegistries.registerSynced(
                registry, Loaded.codec(CODEC), DynamicRegistries.SyncOption.SKIP_WHEN_EMPTY);
        REGISTRIES.add(registry);
        Uniques.register(
                registry,
                PlainUnique::unique,
                (id, access, random) ->
                        Loaded.get(access, registry, id)
                                .flatMap(recipe -> recipe.create(id, random)));
    }

    public static List<ResourceKey<Registry<Loaded<PlainUnique>>>> registries() {
        return List.copyOf(REGISTRIES);
    }

    public static Optional<PlainUnique> of(HolderLookup.Provider access, ItemStack stack) {
        return id(stack)
                .flatMap(key ->
                        REGISTRIES.stream()
                                .flatMap(registry -> Loaded.get(access, registry, key).stream())
                                .findFirst());
    }

    private static final Codec<List<Double>> RANGE =
            Codec.doubleRange(0.5, 2)
                    .listOf(2, 2)
                    .validate(range ->
                            range.getFirst() < range.getLast()
                                    ? DataResult.success(range)
                                    : DataResult.error(() -> "strength needs an increasing range"));
    static final Codec<PlainUnique> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            ResourceLocation.CODEC
                                                    .fieldOf("item")
                                                    .forGetter(PlainUnique::item),
                                            ComponentSerialization.CODEC
                                                    .fieldOf("name")
                                                    .forGetter(PlainUnique::name),
                                            ComponentSerialization.CODEC
                                                    .optionalFieldOf("lore")
                                                    .forGetter(PlainUnique::lore),
                                            RANGE.optionalFieldOf("strength", List.of(1.0, 1.05))
                                                    .forGetter(PlainUnique::strength),
                                            Codec.unboundedMap(
                                                            ResourceLocation.CODEC,
                                                            Codec.doubleRange(0, 1000))
                                                    .optionalFieldOf("effects", Map.of())
                                                    .forGetter(PlainUnique::effects),
                                            Unique.FIELDS.forGetter(PlainUnique::unique))
                                    .apply(i, PlainUnique::new)),
                    "item",
                    "name",
                    "lore",
                    "strength",
                    "effects",
                    "ability",
                    "frame",
                    "looks",
                    "sources");

    private Optional<ItemStack> create(ResourceLocation id, RandomSource random) {
        ItemStack stack =
                BuiltInRegistries.ITEM
                        .getOptional(item)
                        .map(ItemStack::new)
                        .orElse(ItemStack.EMPTY);
        if (!stack.isDamageableItem()) return Optional.empty();
        double roll =
                strength.getFirst()
                        + random.nextDouble() * (strength.getLast() - strength.getFirst());
        stack.set(
                DataComponents.MAX_DAMAGE,
                Math.max(1, (int) Math.round(stack.getMaxDamage() * roll)));
        stack.set(DataComponents.ITEM_NAME, name);
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                stack,
                tag -> {
                    tag.putString(KEY, id.toString());
                    tag.putDouble("slop_core:strength", roll);
                });
        Uniques.look(stack, unique, 0);
        return Optional.of(stack);
    }

    public static Optional<ResourceLocation> id(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(KEY)
                ? Optional.ofNullable(ResourceLocation.tryParse(data.copyTag().getString(KEY)))
                : Optional.empty();
    }

    private record Piece(GearSlot slot, ItemStack stack, List<GearEffect> effects)
            implements GearPiece {}

    public static void worn(Player player, List<GearPiece> pieces) {
        if (REGISTRIES.isEmpty()) return;
        for (EquipmentSlot where : EquipmentSlot.values()) {
            ItemStack stack = player.getItemBySlot(where);
            if (stack.isEmpty() || !stack.has(DataComponents.CUSTOM_DATA)) continue;
            Optional<PlainUnique> found = of(player.registryAccess(), stack);
            if (found.isEmpty() || found.get().effects.isEmpty()) continue;
            GearSlot slot =
                    switch (where) {
                        case MAINHAND, OFFHAND -> GearSlot.WEAPON;
                        case HEAD -> GearSlot.HEAD;
                        case CHEST -> GearSlot.CHEST;
                        case LEGS -> GearSlot.LEGS;
                        case FEET -> GearSlot.FEET;
                        default -> null;
                    };
            if (slot == null
                    || player.getEquipmentSlotForItem(stack)
                            != (where == EquipmentSlot.OFFHAND ? EquipmentSlot.MAINHAND : where))
                continue;
            pieces.add(
                    new Piece(
                            slot,
                            stack,
                            found.get().effects(player.registryAccess(), stack, slot)));
        }
    }

    private List<GearEffect> effects(HolderLookup.Provider access, ItemStack stack, GearSlot slot) {
        double roll =
                stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                        .copyTag()
                        .getDouble("slop_core:strength");
        List<GearEffect> active = new ArrayList<>();
        effects.forEach((id, base) ->
                Gear.effect(access, id)
                        .ifPresent(effect -> {
                            double amount =
                                    Math.min(
                                            base * roll,
                                            effect.maximum().orElse(Double.POSITIVE_INFINITY));
                            var asleep = GearEffect.unable(effect, slot, CombatSignals.isActive());
                            active.add(new GearEffect(id, Optional.of(effect), amount, asleep));
                        }));
        return List.copyOf(active);
    }
}
