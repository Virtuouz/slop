package io.github.virtuouz.slop.vigils.fire;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.loot.LootBags;
import io.github.virtuouz.slop.vigils.SlopVigils;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * Every boss of Slop Bosses surely leaves a campfire: in each bag, or among its drops if it has no
 * bags. Only the names of its loot tables are known here, so without that mod nothing happens.
 */
public final class BossFires {
    private static final String BOSSES = "slop_bosses";
    private static final String BAGS = "bags/";
    private static final String DROPS = "entities/";

    private BossFires() {}

    /** True if there is no such kind of bag. Known only once all data is read, so not before. */
    private record NoBag(ResourceLocation kind) implements LootItemCondition {
        private static final MapCodec<NoBag> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(ResourceLocation.CODEC.fieldOf("kind").forGetter(NoBag::kind))
                                .apply(i, NoBag::new));
        private static final LootItemConditionType TYPE = new LootItemConditionType(CODEC);

        @Override
        public LootItemConditionType getType() {
            return TYPE;
        }

        @Override
        public boolean test(LootContext context) {
            return !LootBags.exists(kind);
        }
    }

    public static void register() {
        Registry.register(
                BuiltInRegistries.LOOT_CONDITION_TYPE, SlopVigils.id("no_bag"), NoBag.TYPE);
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            ResourceLocation id = key.location();
            int count = SlopVigils.CONFIG.get().fromBosses();
            if (!id.getNamespace().equals(BOSSES) || count == 0) {
                return;
            }
            if (id.getPath().startsWith(BAGS)) {
                table.withPool(fires(Vigil.ITEM, count));
            } else if (id.getPath().startsWith(DROPS)) {
                ResourceLocation kind = id.withPath(path -> path.substring(DROPS.length()));
                table.withPool(fires(Vigil.ITEM, count).when(() -> new NoBag(kind)));
            }
        });
    }

    private static LootPool.Builder fires(ItemLike fire, int count) {
        return LootPool.lootPool()
                .add(
                        LootItem.lootTableItem(fire)
                                .apply(
                                        SetItemCountFunction.setCount(
                                                ConstantValue.exactly(count))));
    }
}
