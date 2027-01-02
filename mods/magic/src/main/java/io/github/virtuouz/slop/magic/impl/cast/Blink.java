package io.github.virtuouz.slop.magic.impl.cast;

import static io.github.virtuouz.slop.magic.SlopMagic.id;
import static io.github.virtuouz.slop.magic.impl.cast.TrialOrnament.FIRST;

import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.magic.api.SpellShape;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Blink {
    public static final ResourceLocation ID = id("trial_blink");

    private Blink() {}

    static boolean cast(ServerPlayer p, int key) {
        if (Cooldowns.left(p, ID) > 0) {
            p.playNotifySound(SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, .35f, .55f);
            return false;
        }
        if (!Casting.canDefend(p)) return false;
        int forward = key / 3 - 1, left = key % 3 - 1;
        Vec3 way =
                new Vec3(left, 0, forward == 0 && left == 0 ? -1 : forward)
                        .normalize()
                        .yRot((float) -Math.toRadians(p.getYRot()));
        Vec3 end = destination(p, way);
        if (end.distanceToSqr(p.position()) < .01
                || !MayMove.ask(new MayMove.Request(p, ID, Optional.of(end)))) return false;
        Cooldowns.start(p, ID, FIRST.teleportRest());
        var cast = StaffTrial.context(p);
        for (Vec3 at : new Vec3[] {p.position(), end})
            new SpellShape(
                            SpellShape.next(),
                            id(at == end ? "arrival" : "departure"),
                            at.add(0, 1, 0),
                            way,
                            0,
                            1,
                            0,
                            1,
                            0,
                            0,
                            9)
                    .show(cast);
        p.teleportTo(end.x, end.y, end.z);
        return true;
    }

    static Vec3 destination(ServerPlayer p, Vec3 way) {
        var level = p.serverLevel();
        Vec3 origin = p.position(), last = origin;
        AABB body = p.getBoundingBox();
        boolean grounded = p.onGround();
        double y = 0;
        for (int i = 1; i <= FIRST.distance() * 8; i++) {
            Vec3 step = way.scale(i / 8.0);
            AABB box = body.move(step).move(0, y, 0);
            if (!level.isLoaded(BlockPos.containing(box.minX, box.minY, box.minZ))
                    || !level.isLoaded(BlockPos.containing(box.minX, box.minY, box.maxZ))
                    || !level.isLoaded(BlockPos.containing(box.maxX, box.minY, box.minZ))
                    || !level.isLoaded(BlockPos.containing(box.maxX, box.minY, box.maxZ))
                    || !level.getWorldBorder().isWithinBounds(box)) break;
            if (!level.noBlockCollision(p, box)) {
                if (!grounded
                        || !level.noBlockCollision(
                                p, body.move(last.subtract(origin)).expandTowards(0, 1, 0))
                        || !level.noBlockCollision(p, box.move(0, 1, 0))) break;
                y++;
                box = box.move(0, 1, 0);
            }
            if (box.maxY > level.getMaxBuildHeight() || box.minY < level.getMinBuildHeight()) break;
            if (grounded) {
                double floor = Double.NEGATIVE_INFINITY;
                for (var shape : level.getBlockCollisions(p, box.expandTowards(0, -3.001, 0))) {
                    floor = Math.max(floor, shape.bounds().maxY);
                }
                if (floor < box.minY - 3.00001) break;
                y += floor - box.minY;
                box = box.move(0, floor - box.minY, 0);
            }
            if (!level.noCollision(p, box) || level.containsAnyLiquid(box)) break;
            last = origin.add(step).add(0, y, 0);
        }
        return last;
    }
}
