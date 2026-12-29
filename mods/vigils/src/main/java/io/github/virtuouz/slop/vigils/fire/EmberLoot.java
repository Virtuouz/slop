package io.github.virtuouz.slop.vigils.fire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.List;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.Util;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;

/**
 * Embers of distant fires, found in chests. The loot table {@code slop_vigils:distant_ember} is
 * added to the chests the config names. Its function {@code slop_vigils:distant_fire} makes the
 * item an ember of a fire that no player placed, in the same dimension and at least {@code away}
 * blocks off. If the world has none, or the finder knows them all, there is no ember.
 */
public final class EmberLoot extends LootItemConditionalFunction {
    private static final int AWAY = 500;
    private static final ResourceKey<LootTable> TABLE =
            ResourceKey.create(Registries.LOOT_TABLE, SlopVigils.id("distant_ember"));

    private static final MapCodec<EmberLoot> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    commonFields(i)
                            .and(
                                    Codec.intRange(0, Integer.MAX_VALUE)
                                            .optionalFieldOf("away", AWAY)
                                            .forGetter(function -> function.away))
                            .apply(i, EmberLoot::new));
    private static final LootItemFunctionType<EmberLoot> TYPE = new LootItemFunctionType<>(CODEC);

    private final int away;

    private EmberLoot(List<LootItemCondition> conditions, int away) {
        super(conditions);
        this.away = away;
    }

    public static void register() {
        Registry.register(
                BuiltInRegistries.LOOT_FUNCTION_TYPE, SlopVigils.id("distant_fire"), TYPE);
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (SlopVigils.CONFIG.get().embers().chests().contains(key.location())) {
                table.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(TABLE)));
            }
        });
    }

    @Override
    public LootItemFunctionType<EmberLoot> getType() {
        return TYPE;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        ServerLevel level = context.getLevel();
        Vec3 from = context.getParamOrNull(LootContextParams.ORIGIN);
        ServerPlayer finder =
                context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player
                        ? player
                        : null;
        List<Fire> distant =
                Fires.of(level.getServer()).all().stream()
                        .filter(fire -> fire.owner().equals(Util.NIL_UUID) && fire.open())
                        .filter(fire -> fire.at().dimension() == level.dimension())
                        .filter(fire -> from == null || isAway(from, fire))
                        .filter(fire -> finder == null || !Known.knows(finder, fire.id()))
                        .toList();
        if (distant.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Fire fire = Util.getRandom(distant, context.getRandom());
        stack.set(Ember.TYPE, Ember.of(fire, false, level.getGameTime()));
        return stack;
    }

    private boolean isAway(Vec3 from, Fire fire) {
        double x = fire.at().pos().getX() - from.x;
        double z = fire.at().pos().getZ() - from.z;
        return x * x + z * z >= (double) away * away;
    }
}
