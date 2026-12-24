package io.github.virtuouz.slop.weapons.impl.gem;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * How players find gems: the loot table {@code slop_weapons:gems} is added to the chests the config
 * names, and its function {@code slop_weapons:gem} picks one by weight.
 */
public final class GemLoot extends LootItemConditionalFunction {
    public static final ResourceKey<LootTable> TABLE =
            ResourceKey.create(Registries.LOOT_TABLE, GemTypes.id("gems"));

    private static final MapCodec<GemLoot> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    commonFields(i)
                            .and(
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("gem")
                                            .forGetter(function -> function.gem))
                            .apply(i, GemLoot::new));

    private static final LootItemFunctionType<GemLoot> TYPE = new LootItemFunctionType<>(CODEC);

    private final Optional<ResourceLocation> gem;

    private GemLoot(List<LootItemCondition> conditions, Optional<ResourceLocation> gem) {
        super(conditions);
        this.gem = gem;
    }

    static void register() {
        Registry.register(BuiltInRegistries.LOOT_FUNCTION_TYPE, GemTypes.id("gem"), TYPE);
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (WeaponConfig.file().get().gemChests().contains(key.location())) {
                table.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(TABLE)));
            }
        });
    }

    @Override
    public LootItemFunctionType<GemLoot> getType() {
        return TYPE;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        return gem.or(() -> pick(context.getLevel().registryAccess(), context.getRandom()))
                .map(GemItem::of)
                .orElse(ItemStack.EMPTY);
    }

    private static Optional<ResourceLocation> pick(
            HolderLookup.Provider registries, RandomSource random) {
        record Choice(ResourceLocation id, int weight) {}
        List<Choice> choices = new ArrayList<>();
        registries
                .lookupOrThrow(WeaponRegistries.GEMS)
                .listElements()
                .forEach(holder ->
                        holder.value()
                                .value()
                                .filter(data -> data.weight() > 0)
                                // Of no use to anyone without the engine.
                                .filter(data ->
                                        CombatSignals.isActive() || !data.behavior().oneHanded())
                                .ifPresent(data ->
                                        choices.add(
                                                new Choice(
                                                        holder.key().location(), data.weight()))));
        // A roll mustn't depend on loading order.
        choices.sort(Comparator.comparing(Choice::id));
        int total = choices.stream().mapToInt(Choice::weight).sum();
        int roll = total > 0 ? random.nextInt(total) : 0;
        for (Choice choice : choices) {
            roll -= choice.weight();
            if (roll < 0) {
                return Optional.of(choice.id());
            }
        }
        return Optional.empty();
    }
}
