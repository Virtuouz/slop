package io.github.virtuouz.slop.core.impl.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.TierRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * One kind of loot bag.
 *
 * @param lootTable what is drawn when it is opened
 * @param color of the name, which says how rare the bag is
 * @param look the model {@code <namespace>:item/loot_bag/<path>}, or the kind's own ID if left out
 * @param gear what it asks the mods with gear for, next to the loot table
 */
public record BagKind(
        ResourceKey<LootTable> lootTable,
        Component name,
        TextColor color,
        Optional<ResourceLocation> look,
        Optional<Gear> gear) {
    private static final TextColor WHITE = TextColor.fromRgb(0xffffff);

    static final Codec<BagKind> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceKey.codec(Registries.LOOT_TABLE)
                                            .fieldOf("loot_table")
                                            .forGetter(BagKind::lootTable),
                                    ComponentSerialization.CODEC
                                            .fieldOf("name")
                                            .forGetter(BagKind::name),
                                    TextColor.CODEC
                                            .optionalFieldOf("color", WHITE)
                                            .forGetter(BagKind::color),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("look")
                                            .forGetter(BagKind::look),
                                    Gear.CODEC.optionalFieldOf("gear").forGetter(BagKind::gear))
                            .apply(i, BagKind::new));

    /**
     * Gear as good as a boss gives, from whichever mod has any. It isn't an entry for loot
     * tables, as the core registers nothing.
     *
     * @param chance from 0 to 1
     */
    public record Gear(double chance, TierRange tiers) {
        private static final Codec<TierRange> TIERS =
                Codec.INT
                        .listOf(2, 2)
                        .comapFlatMap(
                                list ->
                                        TierRange.isValid(list.get(0), list.get(1))
                                                ? DataResult.success(
                                                        new TierRange(list.get(0), list.get(1)))
                                                : DataResult.error(
                                                        () -> "tiers must be [lowest, highest]"),
                                range -> List.of(range.min(), range.max()));
        private static final Codec<Gear> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.doubleRange(0, 1)
                                                .fieldOf("chance")
                                                .forGetter(Gear::chance),
                                        TIERS.fieldOf("tiers").forGetter(Gear::tiers))
                                .apply(i, Gear::new));

        /** Nothing if luck says so, or if no mod has gear. */
        List<ItemStack> draw(ServerPlayer player, RandomSource random) {
            if (random.nextDouble() >= chance) {
                return List.of();
            }
            LootRequest request =
                    new LootRequest(
                            tiers.min(),
                            tiers.max(),
                            Optional.empty(),
                            Optional.empty(),
                            Optional.empty(),
                            Optional.of(GearSource.BOSS));
            return LootRequests.create(request, player.serverLevel(), player, random);
        }
    }
}
