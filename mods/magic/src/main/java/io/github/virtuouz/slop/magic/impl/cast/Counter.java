package io.github.virtuouz.slop.magic.impl.cast;

import static io.github.virtuouz.slop.magic.SlopMagic.id;

import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.spell.Throw;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One server tick's contacts. Keep every picture but send one resultant slide. */
final class Counter {
    private record Hit(Vec3 normal, LivingEntity attacker, int left) {}

    private final List<Hit> hits = new ArrayList<>(3);
    private int tick;
    private static final double R = 1.14;

    boolean current(int now) {
        return tick == now && !hits.isEmpty();
    }

    private static Vec3 chest(ServerPlayer caster, LivingEntity attacker, Vec3 center) {
        Vec3 delta = attacker.getBoundingBox().getCenter().subtract(center);
        if (Math.abs(attacker.getY() - caster.getY()) <= .5) {
            double limit = delta.horizontalDistance() * Math.tan(Math.toRadians(15));
            delta = new Vec3(delta.x, Math.clamp(delta.y, -limit, limit), delta.z);
        }
        return delta.normalize();
    }

    Vec3 hit(ServerPlayer p, DamageSource source, int left, int now) {
        Cast cast = ForceStaff.context(p);
        Vec3 center = p.position().add(0, 1, 0);
        Projectile shot = source.getDirectEntity() instanceof Projectile q ? q : null;
        LivingEntity mob = shot == null && source.getEntity() instanceof LivingEntity e ? e : null;
        Vec3 n = mob == null ? p.getLookAngle() : chest(p, mob, center);
        if (shot != null) {
            // Backtrack the incoming ray to the near surface, even for a fast arrow.
            Vec3 v = shot.getDeltaMovement().normalize(), d = shot.position().subtract(center);
            double proj = d.dot(v);
            Vec3 radial =
                    d.subtract(
                            v.scale(
                                    proj
                                            + Math.sqrt(
                                                    Math.max(
                                                            0,
                                                            R * R - d.lengthSqr() + proj * proj))));
            n = radial.normalize();
            if (n.lengthSqr() < .01) n = v.scale(-1);
            if (n.lengthSqr() < .01) n = p.getLookAngle();
            shot.setOwner(null);
            shot.addTag("slop_magic.repelled");
            shot.setDeltaMovement(n.scale(.85).add(0, .18, 0));
            shot.hurtMarked = true;
        }
        if (n.lengthSqr() < .01) n = p.getLookAngle();
        hits.add(new Hit(n, mob, left));
        new SpellShape(
                        SpellShape.next(),
                        id("counter"),
                        center,
                        n,
                        0,
                        (float) R,
                        0,
                        shot == null ? 1 : .5f,
                        left,
                        0,
                        14)
                .show(cast);
        if (hits.size() == 1) {
            tick = now;
            int release = p.server.getTickCount() + 2;
            Spells.start(
                    cast,
                    () -> {
                        if (p.server.getTickCount() < release) return true;
                        release(cast, center);
                        return false;
                    });
        }
        return n;
    }

    private void release(Cast cast, Vec3 center) {
        var p = cast.caster();
        var targets = new LinkedHashMap<LivingEntity, Hit>();
        Vec3 back = Vec3.ZERO;
        for (Hit h : hits) {
            Vec3 aim = Cast.ahead(h.normal, p.getYRot());
            back = back.subtract(aim.scale(h.left == 2 ? .15 : h.left == 1 ? .25 : .5));
            if (h.attacker != null) targets.put(h.attacker, h);
            if (h.left == 0) {
                double reach = R + 3;
                for (var e :
                        cast.level()
                                .getEntitiesOfClass(
                                        LivingEntity.class,
                                        new AABB(center, center).inflate(reach))) {
                    Vec3 delta = e.getBoundingBox().getCenter().subtract(center);
                    if (delta.lengthSqr() <= reach * reach && p.hasLineOfSight(e))
                        targets.putIfAbsent(e, new Hit(delta.normalize(), e, 0));
                }
            }
        }
        for (var entry : targets.entrySet()) {
            var e = entry.getKey();
            if (e == p
                    || e.level() != cast.level()
                    || e.isSpectator()
                    || p.isAlliedTo(e)
                    || Prison.holds(e)
                    || e instanceof ServerPlayer other
                            && (!p.server.isPvpAllowed() || Effects.areFriends(p, other))) continue;
            Hit h = entry.getValue();
            Throw.repel(cast.towards(h.normal).on(e), 6 - h.left);
        }
        hits.clear();
        if (io.github.virtuouz.slop.core.api.combat.Stagger.recovery(p) == null)
            Recoil.start(p, back.normalize(), back.length(), false);
        cast.level()
                .playSound(
                        null,
                        p.blockPosition(),
                        SoundEvents.GENERIC_EXPLODE.value(),
                        SoundSource.PLAYERS,
                        .75f,
                        .58f);
        cast.level()
                .playSound(
                        null,
                        p.blockPosition(),
                        SoundEvents.FIREWORK_ROCKET_BLAST,
                        SoundSource.PLAYERS,
                        .65f,
                        .68f);
    }
}
