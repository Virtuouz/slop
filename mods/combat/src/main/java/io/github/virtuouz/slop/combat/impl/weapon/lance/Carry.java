package io.github.virtuouz.slop.combat.impl.weapon.lance;

import io.github.virtuouz.slop.combat.impl.weapon.BodyPose;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Only the seat is networked. Rendering follows the same joint as the visible iron. */
public final class Carry {
    static void register() {}

    private static final AttachmentType<Integer> SEAT =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:lance_seat"),
                    b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

    public static int seat(LivingEntity body) {
        return body.getAttachedOrElse(SEAT, -1);
    }

    public static void detach(Mob body) {
        if (body.hasAttached(SEAT)) body.removeAttached(SEAT);
    }

    static void fold(ServerPlayer owner, Mob body, int slot) {
        int seat = owner.getId() * 4 + slot;
        if (seat(body) != seat) body.setAttached(SEAT, seat);
        BodyPose.carry(body, .13 + .045 * (slot % 2), -32 - 6 * slot, 68);
    }
}
