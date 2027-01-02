package io.github.virtuouz.slop.magic.impl.cast;

import static io.github.virtuouz.slop.magic.SlopMagic.id;
import static io.github.virtuouz.slop.magic.impl.cast.StaffKit.FIRST;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Running;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.Focus;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.spell.BuiltIn;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One server clock per cast. The field survives a change of weapon, the beam needs the staff. */
public final class StaffPowers implements Running {
    public static final ResourceLocation BEAM = id("staff_beam"), DOOM = id("small_doom");
    private final Cast cast;
    private final ServerPlayer player;
    private final ItemStack staff;
    private final boolean beam;
    private final int start, number = SpellShape.next();
    private final float damage;
    private final Vec3 center;
    private Vec3 aim;
    private final Map<Integer, Integer> next = new HashMap<>();

    private StaffPowers(ServerPlayer p, boolean beam, Vec3 end) {
        player = p;
        cast = ForceStaff.context(p);
        staff = p.getMainHandItem();
        this.beam = beam;
        start = p.server.getTickCount();
        aim = cast.look();
        center = end;
        damage = (float) Focus.stats(staff, p.level()).damage();
    }

    static boolean start(ServerPlayer p, boolean beam) {
        var key = beam ? BEAM : DOOM;
        if (Cooldowns.left(p, key) > 0 || Downed.is(p)) return false;
        Vec3 from = p.getEyePosition(),
                end = wall(p, from, from.add(p.getLookAngle().scale(beam ? 24 : 16)));
        if (end.distanceToSqr(from) < .25) return false;
        if (!beam && from.distanceToSqr(end) < 256 - .001)
            end = end.subtract(p.getLookAngle().scale(.25));
        var power = new StaffPowers(p, beam, end);
        Cooldowns.start(p, key, beam ? FIRST.beamRest() : FIRST.doomRest());
        if (beam) power.show(BEAM, from, end.subtract(from), 0, 2);
        else power.show(id("doom_throw"), from, end.subtract(from), 0, 6);
        Spells.start(power.cast, power);
        return true;
    }

    static boolean channeling(ServerPlayer player) {
        return ForceStaff.isForceStaff(player.getMainHandItem())
                && Cooldowns.left(player, BEAM) > FIRST.beamRest() - 22;
    }

    private static Vec3 wall(ServerPlayer p, Vec3 a, Vec3 b) {
        if (!p.level().isLoaded(BlockPos.containing(b))) return a;
        return p.level()
                .clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))
                .getLocation();
    }

    private void show(ResourceLocation painter, Vec3 at, Vec3 way, int age, int left) {
        new SpellShape(number, painter, at, way, 0, 1, 0, 1, 0, age, left).show(cast);
    }

    @Override
    public boolean tick() {
        int age = player.server.getTickCount() - start;
        if (beam) return fire(age);
        if (age < 6) return true;
        int elapsed = age - 6;
        if (elapsed >= 95) {
            show(id("collapse"), center, Vec3.ZERO, 0, 26);
            return false;
        }
        if (elapsed % 8 == 0) show(DOOM, center, Vec3.ZERO, elapsed, 95 - elapsed);
        if (FIRST.pulling(elapsed)) field(elapsed);
        return true;
    }

    private boolean fire(int age) {
        if (age >= 22
                || player.getMainHandItem() != staff
                || !MagicItems.holdsWand(player)
                || !Release.mayCast(player)) return false;
        Vec3 from = player.getEyePosition();
        Vec3 turn = player.getLookAngle();
        // Limit the server ray even if a client reports an instantaneous turn.
        double angle = Math.acos(Math.clamp(turn.dot(aim), -1, 1));
        if (angle > .12) {
            Vec3 side = turn.subtract(aim.scale(turn.dot(aim))).normalize();
            if (side.lengthSqr() == 0)
                side =
                        aim.cross(Math.abs(aim.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0))
                                .normalize();
            aim = aim.scale(Math.cos(.12)).add(side.scale(Math.sin(.12)));
        } else aim = turn;
        Vec3 end = wall(player, from, from.add(aim.scale(24)));
        show(BEAM, from, end.subtract(from), age, age == 21 ? 8 : 2);
        if (!FIRST.beamActive(age)) return true;
        if (age == 12)
            Recoil.start(
                    player,
                    Cast.ahead(aim, player.getYRot()).scale(-1),
                    io.github.virtuouz.slop.magic.impl.MagicConfig.get().force().beam(),
                    true);
        for (var target :
                cast.level()
                        .getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(.35))) {
            var box = target.getBoundingBox().inflate(.28);
            if ((box.contains(from) || box.clip(from, end).isPresent()) && enemy(target))
                hit(target, age, 5, damage);
        }
        return true;
    }

    private boolean enemy(LivingEntity target) {
        if (target == player
                || !target.isAlive()
                || target.isSpectator()
                || Downed.is(target)
                || player.isAlliedTo(target)
                || !Effects.mayHarm(player, target)) return false;
        if (target instanceof ServerPlayer other)
            return player.server.isPvpAllowed() && !Effects.areFriends(player, other);
        return target instanceof Enemy || Effects.isBoss(target);
    }

    private void hit(LivingEntity target, int age, int gap, float amount) {
        if (next.getOrDefault(target.getId(), 0) > age) return;
        next.put(target.getId(), age + gap);
        if (Effects.isBoss(target))
            amount *=
                    (float)
                            io.github.virtuouz.slop.magic.impl.MagicConfig.get()
                                    .force()
                                    .bossDamage();
        Effects.damage(player, target, amount, BuiltIn.DAMAGE);
    }

    private void field(int age) {
        for (var target :
                cast.level()
                        .getEntitiesOfClass(
                                LivingEntity.class, new AABB(center, center).inflate(6))) {
            if (!target.isAlive() || target.isSpectator() || Downed.is(target)) continue;
            Vec3 middle = target.getBoundingBox().getCenter(), delta = center.subtract(middle);
            if (delta.lengthSqr() > 36 || wall(player, center, middle).distanceToSqr(middle) > .001)
                continue;
            if (delta.lengthSqr() <= 1.44 && enemy(target)) hit(target, age, 10, damage * .5f);
            if (Immovable.is(target) || Prison.holds(target) || target.isPassenger()) continue;
            Vec3 flat = delta.multiply(1, 0, 1);
            if (flat.lengthSqr() < .01) continue;
            boolean human = target instanceof ServerPlayer;
            // Share the pulse across fields so even overlapping casts leave time to walk out.
            if (human && player.server.getTickCount() % 4 != 0) continue;
            Vec3 force = flat.normalize().scale(human ? .065 : .17);
            if (target instanceof ServerPlayer other) {
                if (!FIRST.pullPlayer(
                                other == player, player.server.isPvpAllowed(), other.onGround())
                        || MayMove.refusal(new MayMove.Request(other, DOOM, Optional.empty()))
                                .isPresent()) continue;
                var ahead = other.getBoundingBox().move(force.scale(10));
                var support = ahead.expandTowards(0, -.65, 0);
                if (other.level().noBlockCollision(other, support)
                        || other.level().containsAnyLiquid(support)) continue;
            }
            Vec3 v = target.getDeltaMovement();
            Vec3 drift = v.multiply(1, 0, 1).add(force);
            // Keep the inward speed below walking acceleration, including overlapping fields.
            if (human && drift.dot(force) < 0) continue;
            double limit = human ? .065 : .25;
            if (drift.horizontalDistance() > limit) drift = drift.normalize().scale(limit);
            target.setDeltaMovement(drift.add(0, v.y, 0));
            target.hurtMarked = true;
        }
    }
}
