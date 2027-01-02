package io.github.virtuouz.slop.magic.impl.cast;

import static io.github.virtuouz.slop.magic.SlopMagic.id;

import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.core.api.combat.StepCurve;
import io.github.virtuouz.slop.magic.api.SpellShape;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Approve a path on the server. Check each slice again after local walking. */
public final class Recoil {
    private Recoil() {}

    // Travel can clear onGround for one tick after a horizontal collision. Test the floor itself.
    private static boolean supported(Player p, Vec3 feet) {
        return !p.level().noBlockCollision(p, new AABB(feet, feet).inflate(.01));
    }

    public static Vec3 clear(Player p, Vec3 movement) {
        if (p.isPassenger() || !supported(p, p.position())) return Vec3.ZERO;
        var level = p.level();
        int n = Math.max(1, (int) Math.ceil(movement.length() * 16));
        Vec3 last = Vec3.ZERO;
        for (int i = 1; i <= n; i++) {
            Vec3 offset = movement.scale((double) i / n), feet = p.position().add(offset);
            var box = p.getBoundingBox().move(offset);
            var floor = BlockPos.containing(feet.add(0, -.01, 0));
            if (!level.isLoaded(floor)
                    || !level.getWorldBorder().isWithinBounds(box)
                    || !level.noBlockCollision(p, box)
                    || level.containsAnyLiquid(box)
                    || !supported(p, feet)) break;
            last = offset;
        }
        return last;
    }

    public static Vec3 slice(Vec3 push, int tick, int duration) {
        return push.scale(
                StepCurve.covered((tick + 1.) / duration)
                        - StepCurve.covered((double) tick / duration));
    }

    public static boolean slide(Player player, Vec3 push, int tick, int duration) {
        Vec3 move = clear(player, slice(push, tick, duration));
        if (move.lengthSqr() == 0) return false;
        player.move(net.minecraft.world.entity.MoverType.SELF, move.add(0, -.01, 0));
        return tick + 1 < duration;
    }

    public static void start(ServerPlayer p, Vec3 back, double distance, boolean beam) {
        start(p, back, distance, beam, beam ? 10 : 5);
    }

    static void start(ServerPlayer p, Vec3 back, double distance, boolean beam, int duration) {
        if (!p.onGround()) return;
        Vec3 way = clear(p, back.scale(distance));
        if (way.lengthSqr() < .0001
                || MayMove.refusal(
                                new MayMove.Request(
                                        p,
                                        beam ? StaffPowers.BEAM : id("trial_blast"),
                                        Optional.of(p.position().add(way))))
                        .isPresent()) return;
        new SpellShape(
                        SpellShape.next(),
                        id("recoil"),
                        p.position(),
                        way,
                        p.getId(),
                        1,
                        0,
                        1,
                        0,
                        0,
                        duration)
                .show(StaffTrial.context(p));
    }
}
