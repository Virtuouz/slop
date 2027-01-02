package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.choice.ChoiceEntry;
import io.github.virtuouz.slop.core.api.choice.ChoiceRow;
import io.github.virtuouz.slop.core.api.choice.Choices;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Five trinkets for BossShots. Nothing in the testbed outside a film. */
public final class ChoiceShots implements ModInitializer, Choices.Provider {
    private static final Map<ServerPlayer, ChoiceRow> ROWS = new WeakHashMap<>();

    @Override
    public void onInitialize() {
        ReactionShots.register();
        if (!System.getProperty("slop.shots", "").isBlank()) {
            Choices.register(ResourceLocation.parse("slop_testbed:trinkets"), this);
        }
    }

    public static void show(ServerPlayer player, int active) {
        long now = player.level().getGameTime();
        var entries =
                List.of(
                        trinket(Items.AMETHYST_SHARD, 24, 0),
                        trinket(Items.BLAZE_POWDER, 8, now + 180),
                        trinket(Items.ENDER_PEARL, 3, 0),
                        trinket(Items.ECHO_SHARD, -1, now + 105),
                        trinket(Items.GHAST_TEAR, 16, 0));
        ROWS.put(player, new ChoiceRow(entries, active, Optional.of(entries.get(1).id())));
    }

    private static ChoiceEntry trinket(Item item, int amount, long ready) {
        return new ChoiceEntry(
                BuiltInRegistries.ITEM.getKey(item), new ItemStack(item), amount, ready, 200);
    }

    @Override
    public Optional<ChoiceRow> row(ServerPlayer player) {
        return Optional.ofNullable(ROWS.get(player));
    }

    @Override
    public void save(ServerPlayer player, ChoiceRow row) {
        ROWS.put(player, row);
    }
}
