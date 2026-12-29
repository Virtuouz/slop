package io.github.virtuouz.slop.occupations.skill;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.occupations.impl.Mining;
import io.github.virtuouz.slop.occupations.impl.MiningSite;
import java.util.EnumSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

record Dig() implements Skill {
    static final MapCodec<Dig> CODEC = MapCodec.unit(new Dig());
    private static final AttachmentType<Fight> BLOCKS = Fight.counter("dug");

    @Override
    public Type type() {
        return Type.DIG;
    }

    @Override
    public Runnable start(Mob mob) {
        return Fight.start(mob, BLOCKS, new MiningGoal(mob));
    }

    private static final class MiningGoal extends Goal {
        private final Mob mob;
        private final ServerLevel level;
        private Player target;
        private BlockPos pos;
        private BlockState state;
        private int ticks;
        private boolean done;

        MiningGoal(Mob mob) {
            this.mob = mob;
            level = (ServerLevel) mob.level();
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            if (!(mob.getTarget() instanceof Player player)) {
                return false;
            }
            target = player;
            if (!ready()) {
                return false;
            }
            pos = obstruction();
            if (pos == null || !MiningSite.allowed(level, mob, target, pos)) {
                return false;
            }
            state = level.getBlockState(pos);
            return true;
        }

        private boolean ready() {
            Mining rules = SlopOccupations.CONFIG.get().mining();
            Fight fight = Fight.of(mob, BLOCKS);
            return rules.enabled()
                    && Fight.fighting(mob, target)
                    && mob.onGround()
                    && mob.closerThan(target, 16)
                    && Math.abs(mob.getY() - target.getY()) <= 1
                    && (rules.blocksPerFight() == 0 || fight.used() < rules.blocksPerFight())
                    && level.getGameTime() >= fight.next();
        }

        /** Clear the head first so the miner can see again before it forgets its enemy. */
        private BlockPos obstruction() {
            Vec3 toward = target.position().subtract(mob.position()).multiply(1, 0, 1);
            if (toward.horizontalDistance() < 1) {
                return null;
            }
            Vec3 reach = toward.normalize().scale(Math.min(1.6, toward.horizontalDistance()));
            for (double height : new double[] {1.5, 0.5}) {
                Vec3 start = mob.position().add(0, height, 0);
                BlockHitResult hit =
                        level.clip(
                                new ClipContext(
                                        start,
                                        start.add(reach),
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        mob));
                if (hit.getType() == HitResult.Type.BLOCK) {
                    return hit.getBlockPos();
                }
            }
            return null;
        }

        @Override
        public void start() {
            ticks = 0;
            done = false;
            mob.getNavigation().stop();
            mob.setAggressive(true);
        }

        @Override
        public boolean canContinueToUse() {
            return !done;
        }

        @Override
        public void tick() {
            if (done) {
                return;
            }
            if (!ready()
                    || !pos.equals(obstruction())
                    || level.getBlockState(pos) != state
                    || !MiningSite.allowed(level, mob, target, pos)) {
                clear();
                return;
            }
            Mining rules = SlopOccupations.CONFIG.get().mining();
            Vec3 at = pos.getCenter();
            mob.getLookControl().setLookAt(at.x, at.y, at.z);
            if (ticks % 9 == 0) {
                mob.swing(InteractionHand.MAIN_HAND);
                level.playSound(
                        null,
                        pos,
                        state.getSoundType().getHitSound(),
                        SoundSource.HOSTILE,
                        1.6F,
                        0.8F);
                level.sendParticles(
                        new BlockParticleOption(ParticleTypes.BLOCK, state),
                        at.x,
                        at.y,
                        at.z,
                        16,
                        0.4,
                        0.4,
                        0.4,
                        0.08);
            }
            level.destroyBlockProgress(mob.getId(), pos, 10 * ticks / rules.breakTicks());
            if (++ticks >= rules.breakTicks()) {
                clear();
                if (level.destroyBlock(pos, true, mob)) {
                    Fight.spend(mob, BLOCKS, rules.pauseTicks());
                }
            }
        }

        private void clear() {
            level.destroyBlockProgress(mob.getId(), pos, -1);
            done = true;
        }

        @Override
        public void stop() {
            if (!done) {
                clear();
            }
            mob.setAggressive(false);
        }
    }
}
