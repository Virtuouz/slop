package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.net.KnightCue;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class ShieldCover {
    private ShieldCover() {}

    static boolean behind(Vec3 offset, Vec3 face) {
        return offset.lengthSqr() <= 9
                && offset.horizontalDistanceSqr() > 0
                && -offset.dot(face) >= offset.horizontalDistance() * Math.cos(Math.toRadians(50));
    }

    private static boolean ally(ServerPlayer knight, ServerPlayer other) {
        return knight != other
                && other.isAlive()
                && !other.isSpectator()
                && (!knight.server.isPvpAllowed() || knight.isAlliedTo(other))
                && behind(
                        other.position().subtract(knight.position()),
                        StepWay.FORWARD.in(knight.getYRot()))
                && knight.hasLineOfSight(other);
    }

    static void pay(ServerPlayer knight, double damage) {
        KnightCue.send(knight, "", 0, (float) damage);
        var settings = CombatConfig.get().block();
        double cost =
                BlockRules.cost(settings, damage)
                        * settings.shieldCostFactor()
                        * ArmorWeight.of(knight).blockCost();
        Staminas.spend(knight, Math.min(cost, Staminas.get(knight)));
    }

    public static boolean leaks(DamageSource source) {
        return source.is(DamageTypeTags.IS_EXPLOSION)
                || source.getDirectEntity() instanceof AbstractArrow arrow
                        && arrow.getPierceLevel() > 0;
    }

    public static float protect(ServerPlayer victim, DamageSource source, float damage) {
        var from = source.getSourcePosition();
        if (from == null || damage <= 0) return damage;
        ServerPlayer regular = null;
        for (var knight : victim.serverLevel().players()) {
            if (!ShieldRules.braced(knight) || knight != victim && !ally(knight, victim)) continue;
            var face = StepWay.FORWARD.in(knight.getYRot());
            // A piercing arrow can already be behind the plane when it reaches the ally.
            if (source.getDirectEntity() instanceof Projectile shot) {
                if (!leaks(source) || shot.getDeltaMovement().dot(face) >= 0) continue;
            } else if (from.subtract(knight.position()).dot(face) <= 0) continue;
            if (Blocks.wall(knight)) {
                var side = StepWay.LEFT.in(knight.getYRot());
                double across =
                        net.minecraft.util.Mth.clamp(
                                from.subtract(knight.position()).dot(side), -1.5, 1.5);
                var hit = knight.position().add(face.scale(.55)).add(side.scale(across));
                knight.serverLevel()
                        .sendParticles(
                                ParticleTypes.ELECTRIC_SPARK,
                                hit.x,
                                hit.y + 1.2,
                                hit.z,
                                7,
                                .08,
                                .1,
                                .08,
                                .05);
                pay(knight, damage);
                return leaks(source) ? damage * .5F : 0;
            }
            if (knight != victim
                    && !source.is(DamageTypeTags.BYPASSES_SHIELD)
                    && !(source.getDirectEntity() instanceof Projectile)) regular = knight;
        }
        if (regular == null) return damage;
        pay(regular, damage);
        return damage * .5F;
    }

    static Vec3 contact(Vec3 start, Vec3 velocity, Vec3 face, double width, double height) {
        double approach = -velocity.dot(face);
        if (approach <= 0) return null;
        double t = (start.dot(face) - .55) / approach;
        if (t < 0 || t > 1) return null;
        Vec3 hit = start.add(velocity.scale(t));
        return hit.y >= 0
                        && hit.y <= height
                        && Math.abs(hit.x * face.z - hit.z * face.x) <= width / 2
                ? hit
                : null;
    }

    static void tick(ServerPlayer knight) {
        if (!ShieldRules.braced(knight)) return;
        var level = knight.serverLevel();
        boolean wall = Blocks.wall(knight);
        boolean guarding = wall;
        for (var other : level.players()) {
            if (!ally(knight, other)) continue;
            guarding = true;
            if (knight.tickCount % 8 == 0)
                level.sendParticles(
                        ParticleTypes.END_ROD,
                        other.getX(),
                        other.getY() + .08,
                        other.getZ(),
                        2,
                        .23,
                        0,
                        .23,
                        0);
        }
        if (!guarding) return;
        var face = StepWay.FORWARD.in(knight.getYRot());
        for (var shot :
                level.getEntitiesOfClass(Projectile.class, knight.getBoundingBox().inflate(16))) {
            if (shot.getOwner() == knight
                    || shot instanceof AbstractArrow arrow && arrow.getPierceLevel() > 0) continue;
            var hit =
                    contact(
                            shot.position().subtract(knight.position()),
                            shot.getDeltaMovement(),
                            face,
                            wall ? 3 : 1.6,
                            wall ? 2.5 : 2);
            if (hit == null) continue;
            var at = hit.add(knight.position());
            if (level.clip(
                                    new ClipContext(
                                            shot.position(),
                                            at,
                                            ClipContext.Block.COLLIDER,
                                            ClipContext.Fluid.NONE,
                                            shot))
                            .getType()
                    != HitResult.Type.MISS) continue;
            double damage =
                    shot instanceof AbstractArrow arrow
                            ? Math.ceil(arrow.getBaseDamage() * shot.getDeltaMovement().length())
                            : 4;
            pay(knight, damage);
            level.sendParticles(
                    wall ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CRIT,
                    at.x,
                    at.y,
                    at.z,
                    6,
                    .1,
                    .1,
                    .1,
                    .05);
            shot.discard();
        }
    }
}
