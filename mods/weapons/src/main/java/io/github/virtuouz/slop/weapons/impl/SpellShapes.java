package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.effect.Effects;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

/** Short strokes of light. Each new frame follows the player or the marked enemy. */
public final class SpellShapes {
    public static final SimpleParticleType GHOST = FabricParticleTypes.simple();
    public static final SimpleParticleType PALE = FabricParticleTypes.simple();
    public static final SimpleParticleType VIOLET = FabricParticleTypes.simple();
    public static final SimpleParticleType RED = FabricParticleTypes.simple();
    public static final SimpleParticleType GOLD = FabricParticleTypes.simple();
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private SpellShapes() {}

    static void register() {
        register("ghost", GHOST);
        register("pale", PALE);
        register("violet", VIOLET);
        register("red", RED);
        register("gold", GOLD);
    }

    private static void register(String color, SimpleParticleType type) {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, SpellActions.id("spell_" + color), type);
    }

    private static Vec3 forward(ServerPlayer player, LivingEntity target) {
        Vec3 delta = target.position().subtract(player.position()).multiply(1, 0, 1);
        return delta.lengthSqr() < 1e-5
                ? Vec3.directionFromRotation(0, player.getYRot())
                : delta.normalize();
    }

    /** A pale weapon cuts diagonally down across the near face of the enemy. */
    static void echo(ServerPlayer player, LivingEntity target, Item weapon, double progress) {
        ServerLevel level = player.serverLevel();
        Vec3 forward = forward(player, target);
        Vec3 side = forward.cross(UP);
        boolean hammer = weapon == WeaponItems.HAMMER;
        double length =
                weapon == WeaponItems.DAGGER
                        ? 0.85
                        : weapon == WeaponItems.ULTRA_GREATSWORD ? 2.5 : hammer ? 1.75 : 1.35;
        double angle = 1.35 - 2.1 * progress;
        Vec3 across = side.add(forward.scale(0.65)).normalize();
        Vec3 axis = across.scale(Math.cos(angle)).add(UP.scale(Math.sin(angle)));
        Vec3 edge = UP.scale(Math.cos(angle)).subtract(across.scale(Math.sin(angle)));
        Vec3 middle =
                target.getBoundingBox()
                        .getCenter()
                        .subtract(forward.scale(target.getBbWidth() * 0.5 + 0.18))
                        .add(0, 0.72 * (1 - progress), 0);
        Vec3 grip = middle.subtract(axis.scale(length * 0.5));
        Vec3 tip = grip.add(axis.scale(length));
        Effects.line(level, GHOST, grip, tip, 0.03);
        if (hammer) {
            Vec3 back = tip.subtract(axis.scale(0.28));
            for (double sign : new double[] {-1, 1}) {
                Vec3 sideEdge = edge.scale(sign * 0.27);
                Effects.line(level, GHOST, tip, tip.add(sideEdge), 0.04);
                Effects.line(level, GHOST, tip.add(sideEdge), back.add(sideEdge), 0.04);
                Effects.line(level, GHOST, back, back.add(sideEdge), 0.04);
            }
        } else {
            Vec3 guard = grip.add(axis.scale(length * 0.24));
            Vec3 span = edge.scale(length * 0.17);
            Effects.line(level, GHOST, guard.subtract(span), guard.add(span), 0.04);
            Vec3 width = span.scale(0.31);
            Effects.line(level, GHOST, guard.add(width), tip, 0.03);
            Effects.line(level, GHOST, guard.subtract(width), tip, 0.03);
        }
    }

    static void charge(ServerPlayer player, boolean offhand, double fraction) {
        Vec3 front = player.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90);
        Vec3 up = right.cross(front);
        boolean left = (player.getMainArm() == HumanoidArm.LEFT) != offhand;
        Vec3 hand = left ? right.scale(-1) : right;
        Vec3 start =
                player.getEyePosition()
                        .add(front.scale(0.8))
                        .add(hand.scale(0.39))
                        .subtract(up.scale(0.4));
        Vec3 along = up.scale(0.12).add(front.scale(0.065)).add(hand.scale(0.065));
        Vec3 across = hand.subtract(front.scale(0.65)).normalize();
        for (int i = 0; i < (int) (4 * fraction); i++) {
            Vec3 center = start.add(along.scale(i));
            diamond(player.serverLevel(), center, across, up, 0.045, VIOLET);
            if (i == 3) {
                Effects.dot(player.serverLevel(), PALE, center);
            }
        }
    }

    static void flash(ServerLevel level, LivingEntity target) {
        Vec3 at = target.getBoundingBox().getCenter();
        Effects.ring(level, PALE, at, 0.62, 0, 32);
        Effects.line(level, PALE, at.subtract(UP), at.add(UP), 0.045);
        Effects.cloud(level, ParticleTypes.END_ROD, at, 16, new Vec3(0.18, 0.2, 0.18), 0.18);
    }

    static void rune(ServerPlayer player, LivingEntity target, int hits) {
        Vec3 front = forward(player, target);
        Vec3 side = front.cross(UP);
        Vec3 at =
                target.getBoundingBox()
                        .getCenter()
                        .subtract(front.scale(target.getBbWidth() * 0.55 + 0.1));
        ServerLevel level = player.serverLevel();
        double size = 0.18 + Math.min(hits, 8) * 0.014;
        diamond(level, at, side, UP, size, hits < 2 ? RED : GOLD);
        Vec3 spine = UP.scale(size * 1.6);
        Effects.line(level, hits == 0 ? RED : PALE, at.subtract(spine), at.add(spine), 0.04);
        if (hits > 0) {
            diamond(level, at, side, UP, size * 0.5, hits < 4 ? GOLD : PALE);
        }
    }

    private static void diamond(
            ServerLevel level,
            Vec3 center,
            Vec3 side,
            Vec3 up,
            double size,
            SimpleParticleType light) {
        Vec3 top = center.add(up.scale(size));
        Vec3 bottom = center.subtract(up.scale(size));
        Vec3 left = center.subtract(side.scale(size * 0.75));
        Vec3 right = center.add(side.scale(size * 0.75));
        double spacing = Math.min(0.035, size / 3);
        Effects.line(level, light, top, left, spacing);
        Effects.line(level, light, top, right, spacing);
        Effects.line(level, light, bottom, left, spacing);
        Effects.line(level, light, bottom, right, spacing);
    }

    static void burst(ServerLevel level, Vec3 at, double radius) {
        Effects.ring(level, GOLD, at, radius, 0, 64);
        Effects.cloud(level, ParticleTypes.FLAME, at, 20, new Vec3(0.16, 0.3, 0.16), 0.14);
        for (int i = 0; i < 8; i++) {
            Vec3 spoke = Vec3.directionFromRotation(i % 2 == 0 ? 18 : -18, i * 45);
            Effects.line(
                    level, i % 2 == 0 ? RED : GOLD, at, at.add(spoke.scale(radius * 0.7)), 0.08);
        }
    }
}
