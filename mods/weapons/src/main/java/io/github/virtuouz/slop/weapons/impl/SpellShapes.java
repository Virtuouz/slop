package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.effect.Effects;
import java.util.List;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Short strokes of light. Each new frame follows the player or the marked enemy. */
public final class SpellShapes {
    public static final SimpleParticleType PALE = FabricParticleTypes.simple();
    public static final SimpleParticleType VIOLET = FabricParticleTypes.simple();
    public static final SimpleParticleType RED = FabricParticleTypes.simple();
    public static final SimpleParticleType GOLD = FabricParticleTypes.simple();
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private SpellShapes() {}

    static void register() {
        register("pale", PALE);
        register("violet", VIOLET);
        register("red", RED);
        register("gold", GOLD);
    }

    private static void register(String color, SimpleParticleType type) {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, SpellActions.id("spell_" + color), type);
    }

    static Vec3 forward(ServerPlayer player, LivingEntity target) {
        Vec3 delta = target.position().subtract(player.position()).multiply(1, 0, 1);
        return delta.lengthSqr() < 1e-5
                ? Vec3.directionFromRotation(0, player.getYRot())
                : delta.normalize();
    }

    record Crystals(List<Vec3> points, Vec3 across, Vec3 up) {}

    static Crystals crystals(ServerPlayer player, boolean offhand) {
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
        return new Crystals(
                List.of(
                        start,
                        start.add(along),
                        start.add(along.scale(2)),
                        start.add(along.scale(3))),
                across,
                up);
    }

    static void charge(ServerPlayer player, boolean offhand, double fraction) {
        if (fraction < 0.25) {
            return;
        }
        Crystals crystals = crystals(player, offhand);
        for (int i = 0; i < (int) (4 * fraction); i++) {
            Vec3 center = crystals.points().get(i);
            diamond(player.serverLevel(), center, crystals.across(), crystals.up(), 0.045, VIOLET);
            if (i == 3) {
                Effects.dot(player.serverLevel(), PALE, center);
            }
        }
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
}
