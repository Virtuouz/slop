package io.github.virtuouz.slop.bosses.calling;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Who can be called and with what, and the two uses that a call takes. */
public final class Callings {
    /**
     * A held button uses the item again every four ticks. Only a use this long after the last one
     * is a new press, so that nobody confirms what they haven't read yet.
     */
    public static final int NEW_PRESS_TICKS = 12;

    private static final Map<ResourceLocation, Callee> CALLEES = new HashMap<>();
    private static volatile Map<ResourceLocation, Calling> files = Map.of();

    /** Who has been warned, and when. Not saved: after a restart everyone is warned anew. */
    private static final Map<UUID, Press> PRESSES = new HashMap<>();

    private record Press(Item item, long first, long last) {}

    private Callings() {}

    public static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(SlopBosses.id("callings"), Loader::new);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> forgetPresses());
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ItemEntity lying
                    && lying.getItem().getItem() instanceof CallingItem) {
                CallingItem.protect(lying);
            }
        });
    }

    /** For the code of a boss that can be called. */
    public static void register(ResourceLocation boss, Callee callee) {
        CALLEES.put(boss, callee);
    }

    /** How this boss is called, if a data pack hasn't taken it away. */
    public static Optional<Calling> of(ResourceLocation boss) {
        return files.values().stream().filter(calling -> calling.boss().equals(boss)).findFirst();
    }

    /** For tests: what a restart of the server does. */
    public static void forgetPresses() {
        PRESSES.clear();
    }

    /** A player uses a calling item on a block. */
    static void use(ServerPlayer player, BlockPos pos, ItemStack stack) {
        ServerLevel level = player.serverLevel();
        Calling calling =
                files.values().stream()
                        .filter(file -> stack.is(file.item()))
                        .findFirst()
                        .orElse(null);
        Callee callee = calling == null ? null : CALLEES.get(calling.boss());
        if (callee == null) {
            return;
        }
        Optional<Component> refusal =
                calling.place().contains(level, pos)
                        ? callee.refusal(level)
                        : Optional.of(
                                Component.translatable(stack.getDescriptionId() + ".wrong_place"));
        if (refusal.isPresent()) {
            PRESSES.remove(player.getUUID());
            say(player, refusal.get());
            return;
        }
        long now = level.getGameTime();
        Press before = PRESSES.get(player.getUUID());
        boolean warned = before != null && before.item() == stack.getItem();
        if (warned && now - before.last() < NEW_PRESS_TICKS) {
            // Still the same press.
            PRESSES.put(player.getUUID(), new Press(before.item(), before.first(), now));
        } else if (warned && now - before.first() <= Math.round(calling.confirmSeconds() * 20)) {
            PRESSES.remove(player.getUUID());
            boolean spent = !player.hasInfiniteMaterials();
            stack.consume(1, player);
            callee.call(level, calling, spent);
        } else {
            PRESSES.put(player.getUUID(), new Press(stack.getItem(), now, now));
            warn(level, player, calling, callee, stack);
        }
    }

    private static void warn(
            ServerLevel level,
            ServerPlayer caller,
            Calling calling,
            Callee callee,
            ItemStack stack) {
        var lines = callee.warning(level, caller, calling);
        double x = calling.liesAt().x() + 0.5;
        double z = calling.liesAt().z() + 0.5;
        for (ServerPlayer player : level.players()) {
            if (player != caller
                    && Math.hypot(player.getX() - x, player.getZ() - z) > calling.warnedWithin()) {
                continue;
            }
            lines.forEach(player::sendSystemMessage);
            // Where they stand, so that nobody at the rim misses it.
            player.playNotifySound(SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 1, 0.5F);
        }
        say(
                caller,
                Component.translatable(
                        stack.getDescriptionId() + ".confirm",
                        (int) Math.round(calling.confirmSeconds())));
    }

    private static void say(ServerPlayer player, Component text) {
        player.displayClientMessage(
                Component.empty().withStyle(ChatFormatting.GOLD).append(text), true);
    }

    /** One fell out of the world. False if nobody can bring it back. */
    public static boolean fellOut(ItemEntity entity) {
        ItemStack stack = entity.getItem();
        if (!(entity.level() instanceof ServerLevel level)) {
            return false;
        }
        for (Calling calling : files.values()) {
            Callee callee = CALLEES.get(calling.boss());
            if (callee != null && stack.is(calling.item())) {
                return callee.fellOut(level.getServer(), stack.getCount());
            }
        }
        return false;
    }

    /** Reads the files of all data packs. A broken one is named in the log and left out. */
    private static final class Loader extends SimpleJsonResourceReloadListener
            implements IdentifiableResourceReloadListener {
        private final HolderLookup.Provider registries;

        Loader(HolderLookup.Provider registries) {
            super(new Gson(), "slop_calling");
            this.registries = registries;
        }

        @Override
        public ResourceLocation getFabricId() {
            return SlopBosses.id("callings");
        }

        @Override
        protected void apply(
                Map<ResourceLocation, JsonElement> found,
                ResourceManager manager,
                ProfilerFiller profiler) {
            var ops = registries.createSerializationContext(JsonOps.INSTANCE);
            Map<ResourceLocation, Calling> read = new HashMap<>();
            found.forEach((id, json) ->
                    Calling.CODEC
                            .parse(ops, json)
                            .ifSuccess(calling -> read.put(id, calling))
                            .ifError(error ->
                                    SlopBosses.LOGGER.error(
                                            "Calling {} can't be loaded: {}",
                                            id,
                                            error.message())));
            files = Map.copyOf(read);
        }
    }
}
