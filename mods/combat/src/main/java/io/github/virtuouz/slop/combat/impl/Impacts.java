package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.PoseHint.Style;
import io.github.virtuouz.slop.combat.impl.net.ImpactMessage;
import io.github.virtuouz.slop.combat.impl.net.ImpactMessage.Reaction;
import io.github.virtuouz.slop.combat.impl.pose.SwingPose;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.Nullable;

/** The server chooses a visible recoil. Only vanilla and the weapon's effects move the victim. */
final class Impacts {
    private Impacts() {}

    static Reaction reaction(double force, double tilt) {
        if (force <= 0) return Reaction.NONE;
        if (force < .33) return Reaction.FLINCH;
        if (tilt < -.3 && force >= .42) return Reaction.LIFT;
        if (force < .65) return Reaction.STAGGER;
        return tilt > .6 ? Reaction.FALL : Reaction.THROW;
    }

    static void hit(
            ServerPlayer player,
            int number,
            LivingEntity target,
            float damage,
            float yaw,
            float pitch,
            @Nullable SwingPose pose,
            int hand) {
        boolean chop =
                pose != null && (pose.style() == Style.OVERHEAD || pose.style() == Style.SLAM);
        double across =
                pose == null || chop || pose.style() == Style.THRUST ? 0 : hand * pose.side() * 52;
        double angle = Math.toRadians(yaw - across);
        double tilt =
                Math.sin(
                        Math.toRadians(
                                Math.clamp(
                                        pitch
                                                + (chop
                                                        ? 78
                                                        : pose == null || hand == 0
                                                                ? 0
                                                                : pose.tilt()),
                                        -90,
                                        90)));
        boolean moves =
                target instanceof Mob
                        && target.isAlive()
                        && !target.isPassenger()
                        && target.getType() != EntityType.ENDER_DRAGON
                        && !target.getType().is(StaggerBars.STAGGERABLE)
                        && !Immovable.is(target);
        double power = Math.clamp(damage / 21.0 + (pose != null && pose.heavy() ? .24 : 0), .12, 1);
        double force =
                moves ? power * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)) : 0;
        var message =
                new ImpactMessage(
                        player.getId(),
                        number,
                        target.getId(),
                        reaction(force, tilt),
                        (float) -Math.sin(angle),
                        (float) Math.cos(angle),
                        (float) tilt,
                        (float) (moves ? force : power));
        send(player, message);
        for (ServerPlayer watcher : PlayerLookup.tracking(target)) {
            if (watcher != player) send(watcher, message);
        }
    }

    private static void send(ServerPlayer watcher, ImpactMessage message) {
        if (ServerPlayNetworking.canSend(watcher, ImpactMessage.TYPE)) {
            ServerPlayNetworking.send(watcher, message);
        }
    }
}
