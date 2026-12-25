package io.github.virtuouz.slop.core.impl;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.jetbrains.annotations.Nullable;

/** The vanilla boss, which no other mod of ours owns: its death is sent from here. */
public final class DragonMemory {
    /** Who has hurt a dragon. Saved with it, so a restart or their leaving doesn't lose them. */
    private static final AttachmentType<List<UUID>> FOUGHT =
            AttachmentRegistry.createPersistent(
                    ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "fought"),
                    UUIDUtil.CODEC.listOf());

    private DragonMemory() {}

    public static void register() {
        // Asked before the damage, as the last hit leaves no event after it.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            Entity by = source.getEntity();
            if (by instanceof OwnableEntity pet) {
                by = pet.getOwner();
            }
            if (entity instanceof EnderDragon dragon && by instanceof ServerPlayer player) {
                List<UUID> fought = dragon.getAttachedOrElse(FOUGHT, List.of());
                if (!fought.contains(player.getUUID())) {
                    Set<UUID> more = new LinkedHashSet<>(fought);
                    more.add(player.getUUID());
                    dragon.setAttached(FOUGHT, List.copyOf(more));
                }
            }
            return true;
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ServerLevel end = server.getLevel(Level.END);
            catchUp(server, end == null ? null : end.getDragonFight());
        });
    }

    /** A world may have slain its dragon before this was kept. The game itself remembers. */
    public static void catchUp(MinecraftServer server, @Nullable EndDragonFight fight) {
        if (fight != null && fight.hasPreviouslyKilledDragon()) {
            FactRules.catchUp(server, signal(true, Set.of()));
        }
    }

    /**
     * The dragon of the fight died.
     *
     * @param there the players at the island then
     * @param first the first dragon of the world
     */
    public static void died(
            ServerLevel level, EnderDragon dragon, Collection<ServerPlayer> there, boolean first) {
        Set<UUID> players = new LinkedHashSet<>(dragon.getAttachedOrElse(FOUGHT, List.of()));
        for (ServerPlayer player : there) {
            if (!player.isSpectator()) {
                players.add(player.getUUID());
            }
        }
        Signals.send(level.getServer(), signal(first, players));
    }

    private static Signal signal(boolean first, Set<UUID> players) {
        return new Signal(
                Signals.BOSS_DIED,
                Map.of(
                        "source", "minecraft",
                        "boss", "minecraft:ender_dragon",
                        "first", Boolean.toString(first)),
                players);
    }
}
