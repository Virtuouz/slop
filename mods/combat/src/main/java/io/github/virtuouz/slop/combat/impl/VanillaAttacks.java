package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.Movesets;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * With a weapon that has a moveset, vanilla's attack message is dropped: it would be a second,
 * faster way to hit that passes by the swing's clock. Fireballs keep it, since batting one back
 * can't wait for a swing.
 */
public final class VanillaAttacks {
    private VanillaAttacks() {}

    public static boolean atOnce(Entity target) {
        return target.getType().is(EntityTypeTags.REDIRECTABLE_PROJECTILE);
    }

    public static boolean refused(ServerPlayer player, ServerboundInteractPacket packet) {
        boolean[] attack = {false};
        packet.dispatch(
                new ServerboundInteractPacket.Handler() {
                    @Override
                    public void onInteraction(InteractionHand hand) {}

                    @Override
                    public void onInteraction(InteractionHand hand, Vec3 at) {}

                    @Override
                    public void onAttack() {
                        attack[0] = true;
                    }
                });
        if (!attack[0]
                || player.isSpectator()
                || Movesets.of(player.registryAccess(), player.getMainHandItem()).isEmpty()) {
            return false;
        }
        Entity target = packet.getTarget(player.serverLevel());
        return target != null && !atOnce(target);
    }
}
