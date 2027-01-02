package io.github.virtuouz.slop.combat.impl.weapon.hatchet;

import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;

/** Centers in world space. The marker is only an equipment renderer. */
public record PiecePath(Vec3 from, Vec3 to, long start, double speed, double pivot, Vec3 control) {
    public PiecePath(Vec3 from, Vec3 to, long start, double speed, double pivot) {
        this(from, to, start, speed, pivot, Vec3.ZERO);
    }

    private static final StreamCodec<FriendlyByteBuf, PiecePath> CODEC =
            StreamCodec.of(
                    (b, p) -> {
                        b.writeVec3(p.from);
                        b.writeVec3(p.to);
                        b.writeLong(p.start);
                        b.writeDouble(p.speed);
                        b.writeDouble(p.pivot);
                        b.writeVec3(p.control);
                    },
                    b ->
                            new PiecePath(
                                    b.readVec3(),
                                    b.readVec3(),
                                    b.readLong(),
                                    b.readDouble(),
                                    b.readDouble(),
                                    b.readVec3()));
    public static final AttachmentType<PiecePath> PATH =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:hatchet_path"),
                    b -> b.syncWith(CODEC, AttachmentSyncPredicate.all()));
    static final AttachmentType<Long> UNTIL =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:hatchet_wrench"),
                    b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    public Vec3 at(double time) {
        double age = Math.max(0, time - start);
        if (speed == 0) return to;
        if (speed < 0) {
            double u = Math.min(1, age / 5);
            // Sweep out beside the temple before crossing the shoulder line.
            return from.lerp(control, u).lerp(control.lerp(to, u), u);
        }
        double distance = from.distanceTo(to);
        if (distance < 1e-6) return to;
        double u = Math.min(1, age * speed / distance);
        if (speed < 1.1) return from.lerp(to, u * u);
        return from.lerp(to, u).add(0, .32 * u * (1 - u), 0);
    }

    public static boolean checked(Mob mob) {
        return mob.level().getGameTime() < mob.getAttachedOrElse(UNTIL, 0L);
    }

    public static void interrupt(Mob mob) {
        mob.swinging = false;
        mob.swingTime = 0;
        mob.attackAnim = mob.oAttackAnim = 0;
        mob.setAggressive(false);
    }
}
