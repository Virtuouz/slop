package io.github.virtuouz.slop.armor.impl.gem;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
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
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * How players find gems for armor: the config names chests and the loot table each of them also
 * rolls, and in those the function {@code slop_armor:gem} picks one by weight.
 */
public final class GemLoot extends LootItemConditionalFunction {
    private static final MapCodec<GemLoot> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    commonFields(i)
                            .and(
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("gems", List.of())
                                            .forGetter(function -> function.gems))
                            .apply(i, GemLoot::new));
    private static final LootItemFunctionType<GemLoot> TYPE = new LootItemFunctionType<>(CODEC);

    // Empty for any.
    private final List<ResourceLocation> gems;

    private GemLoot(List<LootItemCondition> conditions, List<ResourceLocation> gems) {
        super(conditions);
        this.gems = gems;
    }

    static void register() {
        Registry.register(BuiltInRegistries.LOOT_FUNCTION_TYPE, SlopArmor.id("gem"), TYPE);
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            ResourceLocation gems = ArmorConfig.file().get().gemChests().get(key.location());
            if (gems != null) {
                table.withPool(
                        LootPool.lootPool()
                                .add(
                                        NestedLootTable.lootTableReference(
                                                ResourceKey.create(Registries.LOOT_TABLE, gems))));
            }
        });
    }

    @Override
    public LootItemFunctionType<GemLoot> getType() {
        return TYPE;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        return pick(context.getLevel().registryAccess(), context.getRandom())
                .map(GemItem::of)
                .orElse(ItemStack.EMPTY);
    }

    private Optional<ResourceLocation> pick(HolderLookup.Provider registries, RandomSource random) {
        record Choice(ResourceLocation id, int weight) {}

        List<Choice> choices = new ArrayList<>();
        registries
                .lookupOrThrow(ArmorRegistries.GEMS)
                .listElements()
                .filter(gem -> gems.isEmpty() || gems.contains(gem.key().location()))
                .forEach(gem ->
                        gem.value()
                                .value()
                                .filter(data -> data.weight() > 0)
                                .ifPresent(data ->
                                        choices.add(
                                                new Choice(gem.key().location(), data.weight()))));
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
