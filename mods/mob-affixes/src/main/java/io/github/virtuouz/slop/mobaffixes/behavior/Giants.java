package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What keeps large bosses from getting stuck: trampling, and moving to a target out of reach. */
final class Giants {
    private static final int TRAMPLE_TICKS = 5;

    /** Plants and the like that give way. Crops, containers and solid blocks are not among them. */
    private static final Set<Block> PLANTS =
            Set.of(
                    Blocks.COBWEB,
                    Blocks.VINE,
                    Blocks.CAVE_VINES,
                    Blocks.CAVE_VINES_PLANT,
                    Blocks.WEEPING_VINES,
                    Blocks.WEEPING_VINES_PLANT,
                    Blocks.TWISTING_VINES,
                    Blocks.TWISTING_VINES_PLANT,
                    Blocks.SHORT_GRASS,
                    Blocks.TALL_GRASS,
                    Blocks.FERN,
                    Blocks.LARGE_FERN,
                    Blocks.DEAD_BUSH);

    /** When it last got somewhere, and how far its target was then. */
    private record Progress(long since, double distance) {}

    private static final AttachmentType<Progress> PROGRESS =
            AttachmentRegistry.create(SlopMobAffixes.id("progress"));

    private Giants() {}

    static void trample(ServerLevel level, Mob mob) {
        if (mob.tickCount % TRAMPLE_TICKS != 0
                || Behaviors.isSkull(mob)
                || !AffixedMobs.get(mob).tier().isMiniboss()
                || !SlopMobAffixes.CONFIG.get().giants().trample()
                || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return;
        }
        AABB body = mob.getBoundingBox().inflate(0.4, 0, 0.4);
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        BlockPos.containing(body.minX, body.minY + 0.01, body.minZ),
                        BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (gives(state) && !TemporaryWebs.contains(level, pos)) {
                level.destroyBlock(pos, true, mob);
            }
        }
    }

    static boolean gives(BlockState state) {
        return state.is(BlockTags.LEAVES)
                || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.SAPLINGS)
                || PLANTS.contains(state.getBlock());
    }

    /** It started a move, so it isn't stuck. */
    static void busy(Mob mob) {
        mob.removeAttached(PROGRESS);
    }

    /** Moves it next to a target it has neither got closer to nor attacked for too long. */
    static void closeIn(Mob mob, boolean free) {
        LivingEntity target = mob.getTarget();
        double seconds = SlopMobAffixes.CONFIG.get().giants().unreachableSeconds();
        if (!free
                || seconds <= 0
                || mob.isNoAi()
                || mob.isPassenger()
                || target == null
                || target.level() != mob.level()
                || !Effects.canAffect(target)
                || AreaAttacks.inReach(mob, target, 2)) {
            busy(mob);
            return;
        }
        long now = mob.level().getGameTime();
        double distance = mob.distanceTo(target);
        Progress last = mob.getAttached(PROGRESS);
        if (last == null || distance < last.distance - 1) {
            mob.setAttached(PROGRESS, new Progress(now, distance));
        } else if (now - last.since >= Math.round(seconds * 20)) {
            busy(mob);
            moveNextTo(mob, target);
        }
    }

    private static void moveNextTo(Mob mob, LivingEntity target) {
        ServerLevel level = (ServerLevel) mob.level();
        double out = mob.getBbWidth() / 2 + 2;
        for (int up : new int[] {0, 1, -1, 2, -2, 3, -3}) {
            for (int i = 0; i < 8; i++) {
                Vec3 around = Fx.around(target.position(), out, Math.PI * i / 4);
                BlockPos floor = BlockPos.containing(around.x, around.y + up - 0.5, around.z);
                Vec3 spot = new Vec3(around.x, floor.getY() + 1, around.z);
                AABB box = mob.getBoundingBox().move(spot.subtract(mob.position())).deflate(0.01);
                if (level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                        && level.noCollision(mob, box)
                        && !level.containsAnyLiquid(box)) {
                    vanish(level, mob);
                    mob.teleportTo(spot.x, spot.y, spot.z);
                    mob.getNavigation().stop();
                    vanish(level, mob);
                    return;
                }
            }
        }
    }

    /** Seen and heard, so that nobody is ambushed without a clue. */
    private static void vanish(ServerLevel level, Mob mob) {
        Vec3 middle = mob.getBoundingBox().getCenter();
        double size = mob.getBbHeight() / 3;
        Fx.burst(level, ParticleTypes.LARGE_SMOKE, middle, 40, size, 0.02);
        Fx.burst(level, ParticleTypes.PORTAL, middle, 60, size, 0.2);
        Fx.sound(level, middle, SoundEvents.ENDERMAN_TELEPORT, 2, 0.5);
    }
}
