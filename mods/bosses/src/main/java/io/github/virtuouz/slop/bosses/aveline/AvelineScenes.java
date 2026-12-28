package io.github.virtuouz.slop.bosses.aveline;

import io.github.virtuouz.slop.bosses.aveline.AvelineBoxes.Box;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What is heard and felt around Aveline while she changes and dies: dust, wind and light that reach
 * the players without hurting them, and the sound of every piece of armor. The moments are those of
 * her clips in aveline_story.mjs; AvelineScenesTest holds the two together.
 */
final class AvelineScenes {
    private static final ParticleOptions BLACK_ASH =
            new BlockParticleOption(
                    ParticleTypes.FALLING_DUST, Blocks.BLACK_CONCRETE_POWDER.defaultBlockState());

    private static final ParticleOptions FLUNG_ASH =
            new BlockParticleOption(
                    ParticleTypes.BLOCK, Blocks.LIGHT_GRAY_CONCRETE_POWDER.defaultBlockState());

    private static final double WIND_RANGE = 9;

    private AvelineScenes() {}

    /**
     * @param tick of the clip; below 0 while she comes into it
     */
    static void change(Boss boss, String clip, int tick) {
        if (clip.equals("change_1_2")) {
            armTurns(boss, clip, tick);
        } else if (clip.equals("change_2_3")) {
            heartBreaks(boss, clip, tick);
        }
    }

    /** Fingers, elbow, shoulder; the plates burst; the arm drags her down. */
    private static void armTurns(Boss boss, String clip, int tick) {
        if (tick >= 7 && tick <= 34 && tick % 2 == 0) {
            at(boss, clip, tick, BLACK_ASH, 2);
        }
        switch (tick) {
            case 7, 10, 13 -> sound(boss, SoundEvents.BASALT_BREAK, 1.2F, 1.3F - tick * 0.03F);
            case 20 -> {
                sound(boss, SoundEvents.BASALT_BREAK, 2, 0.6F);
                sound(boss, SoundEvents.BONE_BLOCK_BREAK, 1.5F, 0.6F);
            }
            case 28 -> {
                sound(boss, SoundEvents.BASALT_BREAK, 2.5F, 0.5F);
                sound(boss, SoundEvents.BONE_BLOCK_BREAK, 2, 0.5F);
                boss.shake(0.3F, 6);
            }
            case 34 -> {
                sound(boss, SoundEvents.SHIELD_BREAK, 3, 0.6F);
                sound(boss, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 3, 0.5F);
                gust(boss, 0.35, 28);
                boss.shake(0.7F, 10);
            }
            case 42 -> {
                sound(boss, SoundEvents.MACE_SMASH_GROUND, 3, 0.6F);
                dust(boss, boss.position(), 32, 0.3);
                boss.shake(1, 12);
            }
            case 44, 47 -> sound(boss, SoundEvents.ANVIL_LAND, 0.7F, tick == 44 ? 1.5F : 1.2F);
            default -> {}
        }
    }

    /** She holds it in for four beats, it breaks out, and the wind rises that carries her. */
    private static void heartBreaks(Boss boss, String clip, int tick) {
        switch (tick) {
            case 8, 18, 25, 30 -> {
                sound(boss, SoundEvents.WARDEN_HEARTBEAT, 4, 0.8F + tick * 0.015F);
                light(boss, 12, 0.12);
                boss.shake(0.2F, 4);
            }
            case 34 -> {
                sound(boss, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 4, 0.6F);
                sound(boss, SoundEvents.WIND_CHARGE_BURST.value(), 4, 0.5F);
                gust(boss, 0.45, 40);
                light(boss, 40, 0.45);
                particles(boss, AvelineParticles.SPARK, heart(boss, clip, tick), 30, 0.3, 0.4);
                boss.shake(1.2F, 16);
            }
            case 42 -> sound(boss, SoundEvents.ENDER_DRAGON_FLAP, 2.5F, 0.6F);
            case 54, 66 -> sound(boss, SoundEvents.BREEZE_IDLE_AIR, 2.5F, 0.5F);
            // Her hand has let go, and the empty glove closes on the shaft.
            case 75 -> {
                sound(boss, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 3, 0.5F);
                sound(boss, SoundEvents.NETHERITE_BLOCK_PLACE, 2, 0.6F);
                gust(boss, 0.15, 20);
                boss.shake(0.4F, 6);
            }
            default -> {}
        }
        if (AvelineMoments.LEAVES.contains(tick)) {
            sound(
                    boss,
                    SoundEvents.ARMOR_EQUIP_IRON.value(),
                    1.5F,
                    0.6F + 0.05F * AvelineMoments.LEAVES.indexOf(tick));
        }
        if (tick > 34 && tick < 80 && tick % 3 == 0) {
            rise(boss, tick);
        }
    }

    /**
     * @param tick of the clip; below 0 while she comes into it
     */
    static void death(Boss boss, int tick) {
        switch (tick) {
            // The heat goes out from under her.
            case 4, 9 -> sound(boss, SoundEvents.FIRE_EXTINGUISH, 1.2F, 0.5F);
            // Both knees, and the butt of the scythe.
            case 18 -> {
                sound(boss, SoundEvents.MACE_SMASH_GROUND, 1.5F, 0.6F);
                sound(boss, SoundEvents.CHAIN_STEP, 1.5F, 0.5F);
                dust(boss, boss.position(), 20, 0.15);
                boss.shake(0.5F, 8);
            }
            // The claw comes up to the shaft and doesn't close.
            case 36, 39, 42 -> sound(boss, SoundEvents.BONE_BLOCK_STEP, 1.2F, 0.6F);
            case 48 -> {
                sound(boss, SoundEvents.BASALT_FALL, 2, 0.5F);
                slips(boss, 0.7F);
            }
            case 69 -> slips(boss, 0.6F);
            case 78 -> sound(boss, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.5F, 0.7F);
            // Up once more; the shaft takes all of her weight.
            case 82 -> sound(boss, SoundEvents.LADDER_STEP, 1.5F, 0.5F);
            case 91 -> {
                slips(boss, 0.5F);
                sound(boss, SoundEvents.WOOL_FALL, 2, 0.5F);
            }
            case 104 -> sound(boss, SoundEvents.LADDER_STEP, 1.2F, 0.4F);
            case AvelineMoments.LIES -> {
                sound(boss, SoundEvents.WOOL_FALL, 3, 0.4F);
                sound(boss, SoundEvents.ANVIL_LAND, 0.8F, 0.6F);
                sound(boss, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 2, 0.5F);
                dust(boss, place(boss, AvelineMoments.BODY.get(3)), 16, 0.12);
                dust(boss, place(boss, AvelineMoments.SCYTHE.get(2)), 12, 0.12);
                boss.shake(0.4F, 8);
            }
            case AvelineMoments.CRUMBLES -> {
                sound(boss, SoundEvents.SOUL_ESCAPE.value(), 2, 0.6F);
                sound(boss, SoundEvents.SAND_FALL, 1.5F, 0.5F);
            }
            default -> {}
        }
        if (tick >= 54 && tick <= 75) {
            at(boss, "death", tick, AvelineParticles.ASH, 4);
            if (tick % 3 == 0) {
                at(boss, "death", tick, AvelineParticles.SPARK, 1);
            }
            if (tick % 6 == 0) {
                sound(boss, SoundEvents.SUSPICIOUS_SAND_BREAK, 1, 0.6F);
            }
        }
        if (tick >= AvelineMoments.CRUMBLES && tick <= AvelineMoments.CRUMBLED) {
            crumble(boss, tick);
        }
        for (AvelineMoments.Drop drop : AvelineMoments.DROPS) {
            if (drop.tick() == tick) {
                Vec3 at = place(boss, drop.right(), 0.1, drop.ahead());
                boss.level()
                        .playSound(
                                null,
                                at.x,
                                at.y,
                                at.z,
                                SoundEvents.ANVIL_LAND,
                                SoundSource.HOSTILE,
                                0.5F,
                                drop.pitch() + 0.5F);
                sound(boss, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 2, drop.pitch());
                dust(boss, at, 8, 0.08);
            }
        }
    }

    /** Her hands lose some of the shaft. */
    private static void slips(Boss boss, float pitch) {
        sound(boss, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.5F, pitch);
        sound(boss, SoundEvents.GRINDSTONE_USE, 0.25F, pitch);
    }

    /** Ash rises where her body goes, from her feet to her head and along the scythe. */
    private static void crumble(Boss boss, int tick) {
        double share =
                (tick - AvelineMoments.CRUMBLES)
                        / (double) (AvelineMoments.CRUMBLED - AvelineMoments.CRUMBLES);
        // The model's head is lower than the blade, so it is gone sooner.
        Vec3 body = along(AvelineMoments.BODY, share / 0.75);
        Vec3 scythe = along(AvelineMoments.SCYTHE, share);
        if (share <= 0.85) {
            particles(boss, AvelineParticles.ASH, place(boss, body), 12, 0.24, 0.025);
            particles(boss, AvelineParticles.SPARK, place(boss, body), 2, 0.2, 0.03);
        }
        particles(boss, AvelineParticles.ASH, place(boss, scythe), 6, 0.2, 0.02);
        if (tick % 4 == 0) {
            for (AvelineMoments.Drop drop : AvelineMoments.DROPS) {
                Vec3 at = place(boss, drop.right(), 0.15, drop.ahead());
                particles(boss, AvelineParticles.ASH, at, 3, 0.15, 0.02);
            }
            sound(boss, SoundEvents.SUSPICIOUS_SAND_BREAK, 1, 0.5F);
        }
    }

    /** The place this share of the way along some places. */
    private static Vec3 along(List<Vec3> places, double share) {
        double at = Math.clamp(share, 0, 1) * (places.size() - 1);
        int from = Math.min((int) at, places.size() - 2);
        return places.get(from).lerp(places.get(from + 1), at - from);
    }

    private static Vec3 place(Boss boss, Vec3 spot) {
        return place(boss, spot.x, spot.y, spot.z);
    }

    private static Vec3 place(Boss boss, double right, double up, double ahead) {
        Vec3 front = Vec3.directionFromRotation(0, boss.yBodyRot);
        double scale = boss.getScale();
        return boss.position()
                .add(front.scale(ahead * scale))
                .add(-front.z * right * scale, up * scale, front.x * right * scale);
    }

    /** At the claw, or the hand it grows from. */
    private static void at(Boss boss, String clip, int tick, ParticleOptions what, int count) {
        Box claw = AvelineBoxes.at(clip, "claw", tick);
        if (claw != null) {
            Vec3 at = claw.at();
            particles(
                    boss,
                    what,
                    place(boss, at.x, at.y + claw.height() / 2, at.z),
                    count,
                    claw.width() / 4,
                    0);
        }
    }

    private static Vec3 heart(Boss boss, String clip, int tick) {
        Box chest = AvelineBoxes.at(clip, "torso", tick);
        return chest == null
                ? boss.position().add(0, 2.5 * boss.getScale(), 0)
                : place(boss, chest.at().x, chest.at().y + chest.height() * 0.8, chest.at().z);
    }

    private static void particles(
            Boss boss, ParticleOptions what, Vec3 at, int count, double spread, double speed) {
        ((ServerLevel) boss.level())
                .sendParticles(what, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    /** The ground she stands on, thrown up in a ring that runs outward. */
    private static void dust(Boss boss, Vec3 at, int count, double speed) {
        BlockPos below = BlockPos.containing(at.x, at.y - 0.2, at.z);
        BlockState ground = boss.level().getBlockState(below);
        if (ground.getRenderShape() == RenderShape.INVISIBLE) {
            return;
        }
        ParticleOptions dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        ring(boss, dust, at.add(0, 0.1, 0), 0.6, count, speed, 0.12);
    }

    /** Wind along the ground that reaches the players: dust, and a shove that doesn't hurt. */
    private static void gust(Boss boss, double shove, int count) {
        dust(boss, boss.position(), count, 0.3 + shove);
        ring(boss, FLUNG_ASH, boss.position().add(0, 0.25, 0), 0.8, count, 0.35 + shove, 0.08);
        for (ServerPlayer player : ((ServerLevel) boss.level()).players()) {
            Vec3 away = player.position().subtract(boss.position()).multiply(1, 0, 1);
            double range = WIND_RANGE * Math.max(1, boss.getScale());
            double distance = away.length();
            if (distance > range
                    || distance < 0.01
                    || Math.abs(player.getY() - boss.getY()) > range / 2
                    || player.isSpectator()
                    || player.getAbilities().flying
                    || !boss.hasLineOfSight(player)) {
                continue;
            }
            Vec3 push = away.normalize().scale(shove * (1 - distance / range));
            player.push(push.x, 0, push.z);
            player.hurtMarked = true;
        }
    }

    /** Her own cold light, running out over the ground. */
    private static void light(Boss boss, int count, double speed) {
        ring(boss, AvelineParticles.SPARK, boss.position().add(0, 0.2, 0), 0.9, count, speed, 0.03);
    }

    /** Dust and light drawn up around her in a slow turn. */
    private static void rise(Boss boss, int tick) {
        Vec3 at = boss.position();
        BlockState ground = boss.level().getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
        ServerLevel level = (ServerLevel) boss.level();
        for (int i = 0; i < 4; i++) {
            double turn = tick * 0.21 + i * Math.PI / 2;
            double radius = (1.4 + (tick * 7 + i * 5) % 11 * 0.3) * boss.getScale();
            Vec3 spot = at.add(Math.cos(turn) * radius, 0.1, Math.sin(turn) * radius);
            if (ground.getRenderShape() != RenderShape.INVISIBLE) {
                ParticleOptions dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
                level.sendParticles(dust, spot.x, spot.y, spot.z, 0, 0, 0.35, 0, 1);
            }
            level.sendParticles(AvelineParticles.SPARK, spot.x, spot.y, spot.z, 0, 0, 0.2, 0, 1);
        }
    }

    /** Each particle its own way: one with a count of 0 flies where the numbers after it say. */
    private static void ring(
            Boss boss,
            ParticleOptions what,
            Vec3 middle,
            double radius,
            int count,
            double speed,
            double up) {
        ServerLevel level = (ServerLevel) boss.level();
        for (int i = 0; i < count; i++) {
            double turn = 2 * Math.PI * i / count;
            double x = Math.cos(turn);
            double z = Math.sin(turn);
            level.sendParticles(
                    what,
                    middle.x + x * radius,
                    middle.y,
                    middle.z + z * radius,
                    0,
                    x * speed,
                    up,
                    z * speed,
                    1);
        }
    }

    private static void sound(Boss boss, SoundEvent sound, float volume, float pitch) {
        boss.level()
                .playSound(
                        null,
                        boss.getX(),
                        boss.getY() + 1,
                        boss.getZ(),
                        sound,
                        SoundSource.HOSTILE,
                        volume,
                        pitch);
    }
}
