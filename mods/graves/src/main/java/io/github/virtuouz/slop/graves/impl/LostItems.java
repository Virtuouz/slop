package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.core.api.event.LastCamp;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.mixin.ItemEntityAccessor;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.Util;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

/** One chance to recover one item from the last death. */
final class LostItems implements LastCamp.Losses {
    private static final AttachmentType<UUID> LAST =
            AttachmentRegistry.create(
                    SlopGraves.id("last_death"),
                    builder -> builder.persistent(UUIDUtil.CODEC).copyOnDeath());

    static void register() {
        LastCamp.provideLosses(new LostItems());
    }

    static void death(ServerPlayer player, @Nullable UUID grave) {
        if (grave == null) player.removeAttached(LAST);
        else player.setAttached(LAST, grave);
    }

    /** A discard alone proves nothing. A mob might be wearing it now. */
    static UUID source(ItemEntity item) {
        var stack = item.getItem();
        boolean destroyed = ((ItemEntityAccessor) item).slopGraves$health() <= 0;
        // Burning a box can spill the contents back into the world.
        if (destroyed
                && (stack.has(DataComponents.CONTAINER)
                        || stack.has(DataComponents.BUNDLE_CONTENTS))) return Util.NIL_UUID;
        return destroyed
                        || item.getAge() >= 6000
                        || item.getY() < item.level().getMinBuildHeight() - 64
                ? item.getUUID()
                : Util.NIL_UUID;
    }

    private static Path receipt(MinecraftServer server, UUID grave) {
        return server.getWorldPath(LevelResource.ROOT)
                .resolve("data/slop_graves/claimed")
                .resolve(grave.toString());
    }

    /** A chunk may be older than the receipt after a crash. */
    static boolean loaded(ItemEntity item, ServerLevel level, UUID grave) {
        var file = receipt(level.getServer(), grave);
        if (Files.notExists(file)) return false;
        try {
            if (Files.readString(file).equals(item.getStringUUID())) {
                item.getItem().shrink(1);
                return true;
            }
        } catch (IOException e) {
            SlopGraves.LOGGER.error("Cannot check receipt for {}", grave, e);
        }
        return false;
    }

    @Override
    public Optional<LastCamp.Offer> offer(ServerPlayer player) {
        UUID grave = player.getAttached(LAST);
        if (grave == null
                || !player.isAlive()
                || player.isSpectator()
                || player.isRemoved()
                || !SlopGraves.CONFIG.get().enabled()) return Optional.empty();
        var store = GraveStore.of(player.server);
        if (store.find(grave) != null) return Optional.empty();
        return store.clocks()
                .offer(player.getUUID(), grave)
                .filter(o -> Files.notExists(receipt(player.server, grave)));
    }

    @Override
    public boolean claim(ServerPlayer player, LastCamp.Offer shown) {
        var now = offer(player).orElse(null);
        if (now == null
                || !now.grave().equals(shown.grave())
                || !now.drop().equals(shown.drop())
                || !ItemStack.matches(now.picture(), shown.picture())) return false;
        var inventory = player.getInventory();
        if (inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(now.picture()) < 0)
            return false;
        var file = receipt(player.server, now.grave());
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(
                    file,
                    now.drop().toString(),
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.SYNC);
        } catch (IOException e) {
            SlopGraves.LOGGER.error("Cannot claim from {}", now.grave(), e);
            return false;
        }
        GraveStore.of(player.server).clocks().returned(player.getUUID(), now.drop());
        boolean given = inventory.add(now.picture());
        Moves.save(player);
        return given;
    }
}
