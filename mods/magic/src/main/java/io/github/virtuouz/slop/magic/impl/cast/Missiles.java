package io.github.virtuouz.slop.magic.impl.cast;

import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.effect.Foes;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.Parts;
import io.github.virtuouz.slop.magic.impl.spell.Missile;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Bolts in flight. They are no entities: a point that moves each tick, and a streak that everyone
 * near sees.
 */
public final class Missiles {
    private static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, SlopMagic.id("spell"));

    /** How far a bolt may pass beside something and still hit it, in blocks. */
    private static final float WIDTH = 0.3F;

    private static final double BURST_SHARE = 0.5;

    /** After so many blocks the streak, which starts at the wand, is where the bolt flies. */
    private static final double JOINS = 5;

    private static final List<Flight> FLYING = new ArrayList<>();

    private Missiles() {}

    private static final class Flight {
        final ServerPlayer owner;
        final ServerLevel level;
        final Missile missile;
        final Vec3 direction;
        final Vec3 wand;
        final DustParticleOptions dust;
        final boolean spell;
        Vec3 at;
        double flown;

        Flight(ServerPlayer owner, Missile missile, int color, boolean spell) {
            this.owner = owner;
            this.level = owner.serverLevel();
            this.missile = missile;
            this.spell = spell;
            direction = owner.getLookAngle();
            at = owner.getEyePosition();
            Vec3 right = direction.cross(new Vec3(0, 1, 0)).normalize();
            wand = right.scale(0.35).add(0, -0.3, 0).add(direction.scale(0.6));
            dust = new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), spell ? 1.5F : 0.8F);
        }

        Vec3 seen(Vec3 place, double after) {
            return place.add(wand.scale(Math.max(0, 1 - after / JOINS)));
        }
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.MISSILES.server(server -> FLYING.removeIf(Missiles::ends)));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> FLYING.clear());
    }

    /**
     * Shoots from the owner's eyes, where they look.
     *
     * @param spell a spell of a book, not the wand's own bolt
     */
    public static void shoot(ServerPlayer owner, Missile missile, int color, boolean spell) {
        Flight flight = new Flight(owner, missile, color, spell);
        flight.level.playSound(
                null,
                owner.blockPosition(),
                spell ? SoundEvents.BLAZE_SHOOT : SoundEvents.AMETHYST_BLOCK_HIT,
                SoundSource.PLAYERS,
                spell ? 0.9F : 0.7F,
                spell ? 0.7F : 1.5F);
        // Who stands right in front is hit at once.
        if (!ends(flight)) {
            FLYING.add(flight);
        }
    }

    /** Flies on for a tick. Returns whether that was the end of it. */
    private static boolean ends(Flight flight) {
        double step = Math.min(flight.missile.speed() / 20, flight.missile.range() - flight.flown);
        Vec3 from = flight.at;
        Vec3 to = from.add(flight.direction.scale(step));
        if (step <= 0
                || flight.owner.isRemoved()
                || flight.owner.serverLevel() != flight.level
                || !flight.level.isLoaded(BlockPos.containing(to))) {
            return true;
        }
        HitResult wall =
                flight.level.clip(
                        new ClipContext(
                                from,
                                to,
                                ClipContext.Block.COLLIDER,
                                ClipContext.Fluid.NONE,
                                flight.owner));
        boolean blocked = wall.getType() != HitResult.Type.MISS;
        if (blocked) {
            to = wall.getLocation();
        }
        EntityHitResult struck =
                ProjectileUtil.getEntityHitResult(
                        flight.level,
                        flight.owner,
                        from,
                        to,
                        new AABB(from, to).inflate(1),
                        entity -> mayHit(flight.owner, entity),
                        WIDTH);
        if (struck != null) {
            to = struck.getLocation();
        }
        double before = flight.flown;
        flight.flown += from.distanceTo(to);
        flight.at = to;
        Effects.line(
                flight.level,
                flight.dust,
                flight.seen(from, before),
                flight.seen(to, flight.flown),
                flight.spell ? 0.2 : 0.3);
        if (struck == null && !blocked) {
            return flight.flown >= flight.missile.range() - 1.0E-6;
        }
        strike(flight, struck == null ? null : struck.getEntity());
        return true;
    }

    private static boolean mayHit(ServerPlayer owner, Entity entity) {
        LivingEntity living =
                entity instanceof LivingEntity found
                        ? found
                        : entity instanceof EnderDragonPart part ? part.parentMob : null;
        return living != null
                && living.isAlive()
                && entity.canBeHitByProjectile()
                && io.github.virtuouz.slop.core.api.gear.effect.Effects.mayHarm(owner, living);
    }

    private static void strike(Flight flight, Entity struck) {
        float damage = (float) flight.missile.damage();
        DamageSource source = damage(flight.owner);
        if (struck != null) {
            struck.hurt(source, damage);
        }
        double burst = flight.missile.burst();
        if (burst > 0) {
            for (LivingEntity near :
                    Foes.near(flight.owner, flight.level, flight.at, burst, Optional.empty())) {
                if (near != struck) {
                    near.hurt(source, (float) (damage * BURST_SHARE));
                }
            }
            Effects.ring(flight.level, flight.dust, flight.at, burst, 0, (int) (burst * 14));
            Effects.particles(
                    flight.level,
                    ParticleTypes.FLAME,
                    flight.at.x,
                    flight.at.y,
                    flight.at.z,
                    24,
                    0.2,
                    0.2,
                    0.2,
                    0.08);
            flight.level.playSound(
                    null,
                    BlockPos.containing(flight.at),
                    SoundEvents.FIREWORK_ROCKET_BLAST,
                    SoundSource.PLAYERS,
                    1,
                    0.7F);
        } else {
            Effects.particles(
                    flight.level,
                    flight.dust,
                    flight.at.x,
                    flight.at.y,
                    flight.at.z,
                    8,
                    0.12,
                    0.12,
                    0.12,
                    0);
        }
    }

    private static DamageSource damage(ServerPlayer owner) {
        return new DamageSource(
                owner.registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(DAMAGE),
                owner);
    }
}
