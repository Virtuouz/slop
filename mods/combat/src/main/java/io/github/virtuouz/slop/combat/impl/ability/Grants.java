package io.github.virtuouz.slop.combat.impl.ability;

import java.util.IdentityHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** One consumable event per wielder. The visual hook is also available to observers. */
public final class Grants {
    private record Grant(ResourceLocation ability, long until) {}

    private record Grip(ItemStack stack, Level level) {}

    private static final Map<ServerPlayer, Grip> armed = new IdentityHashMap<>();
    private static final AttachmentType<Grant> GRANT =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:grant"),
                    b ->
                            b.syncWith(
                                    StreamCodec.composite(
                                            ResourceLocation.STREAM_CODEC,
                                            Grant::ability,
                                            ByteBufCodecs.VAR_LONG,
                                            Grant::until,
                                            Grant::new),
                                    AttachmentSyncPredicate.all()));

    public static boolean active(Player player, ResourceLocation ability) {
        var grant = player.getAttached(GRANT);
        if (grant == null
                || !grant.ability.equals(ability)
                || !player.isAlive()
                || player.level().getGameTime() >= grant.until) return false;
        if (!(player instanceof ServerPlayer owner)) return true;
        Grip grip = armed.get(owner);
        return grip != null
                && grip.level == owner.level()
                && grip.stack == owner.getMainHandItem()
                && !grip.stack.isEmpty()
                && !owner.isRemoved();
    }

    public static void arm(ServerPlayer owner, ResourceLocation id, int ticks) {
        armed.put(owner, new Grip(owner.getMainHandItem(), owner.level()));
        owner.setAttached(GRANT, new Grant(id, owner.level().getGameTime() + ticks));
    }

    public static void clear(ServerPlayer player) {
        armed.remove(player);
        player.removeAttached(GRANT);
    }

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            if (victim instanceof ServerPlayer player) clear(player);
            if (source.getEntity() instanceof ServerPlayer owner
                    && source.getDirectEntity() == owner
                    && owner != victim
                    && owner.isAlive()
                    && !owner.isAlliedTo(victim)) {
                AbilityData.slot(owner, 1)
                        .ifPresent(id ->
                                AbilityData.ability(owner.registryAccess(), id)
                                        .filter(a -> a.killWindow() > 0)
                                        .ifPresent(a -> arm(owner, id, a.killWindow())));
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> clear(handler.player));
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            for (var player : java.util.List.copyOf(armed.keySet())) {
                Grant grant = player.getAttached(GRANT);
                if (grant == null || !active(player, grant.ability)) clear(player);
            }
        });
    }
}
