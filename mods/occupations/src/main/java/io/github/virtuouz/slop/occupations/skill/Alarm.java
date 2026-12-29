package io.github.virtuouz.slop.occupations.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.EnumSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

/** A place supplies one floor lever and decides what its redstone signal does. */
public record Alarm(int range, int windupTicks) implements Skill {
    static final MapCodec<Alarm> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    Codec.intRange(1, 64)
                                            .optionalFieldOf("range", 40)
                                            .forGetter(Alarm::range),
                                    Codec.intRange(10, 100)
                                            .optionalFieldOf("windup_ticks", 30)
                                            .forGetter(Alarm::windupTicks))
                            .apply(i, Alarm::new));

    private record Post(GlobalPos lever, boolean spotted) {
        static final Codec<Post> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        GlobalPos.CODEC.fieldOf("lever").forGetter(Post::lever),
                                        Codec.BOOL.fieldOf("spotted").forGetter(Post::spotted))
                                .apply(i, Post::new));
    }

    private static final AttachmentType<Post> POST =
            AttachmentRegistry.create(
                    SlopOccupations.id("alarm_post"), builder -> builder.persistent(Post.CODEC));
    private static final AttachmentType<Boolean> WATCH =
            AttachmentRegistry.create(SlopOccupations.id("watch"));

    public static boolean watching(Mob mob) {
        return mob.hasAttached(WATCH);
    }

    public static void forget(Mob mob) {
        mob.removeAttached(POST);
    }

    public static boolean assign(Mob mob, BlockPos pos) {
        if (!watching(mob) || !ready(mob, pos)) return false;
        mob.setAttached(
                POST, new Post(GlobalPos.of(mob.level().dimension(), pos.immutable()), false));
        return true;
    }

    private static boolean ready(Mob mob, BlockPos pos) {
        if (!pos.closerToCenterThan(mob.position(), 32)
                || mob.level().getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4)
                        == null) return false;
        BlockState state = mob.level().getBlockState(pos);
        return state.getBlock() instanceof LeverBlock
                && state.getValue(LeverBlock.FACE) == AttachFace.FLOOR
                && !state.getValue(LeverBlock.POWERED);
    }

    @Override
    public Type type() {
        return Type.ALARM;
    }

    @Override
    public Runnable start(Mob mob) {
        mob.setAttached(WATCH, true);
        Runnable end = Goals.add(Goals.actions(mob), -1, new Watch(mob));
        return () -> {
            end.run();
            mob.removeAttached(WATCH);
        };
    }

    private final class Watch extends Goal {
        private final Mob mob;
        private final ServerLevel level;
        private final TargetingConditions players;
        private Post current;
        private int windup;
        private int retry;

        Watch(Mob mob) {
            this.mob = mob;
            level = (ServerLevel) mob.level();
            players =
                    TargetingConditions.forCombat()
                            .range(range)
                            .selector(target ->
                                    !(mob instanceof Piglin) || !PiglinAi.isWearingGold(target));
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return mob.isAlive();
        }

        @Override
        public void start() {
            mob.getNavigation().stop();
            mob.stopUsingItem();
            mob.setAggressive(false);
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
            if (mob.isSprinting()) mob.setSprinting(false);
            if (windup > 0) mob.stopUsingItem();
            windup = 0;
            retry = 0;
        }

        @Override
        public void tick() {
            Post post = mob.getAttached(POST);
            if (current != post) {
                stop();
                current = post;
            }
            if (post == null || !mob.isAlive()) return;
            BlockPos pos = post.lever.pos();
            if (level.dimension() != post.lever.dimension()
                    || !ready(mob, pos)
                    || mob.isPassenger()) {
                stop();
                return;
            }
            if (!post.spotted) {
                watch(post);
            } else if (!mob.blockPosition().equals(pos) || !mob.onGround()) {
                runTo(pos);
            } else {
                blow(pos);
            }
        }

        private void watch(Post post) {
            if (mob.tickCount % 5 != 0) return;
            Player intruder = level.getNearestPlayer(players, mob);
            if (intruder == null) return;
            mob.getLookControl().setLookAt(intruder, 90, 60);
            mob.playSound(
                    mob instanceof Piglin
                            ? SoundEvents.PIGLIN_ANGRY
                            : SoundEvents.PILLAGER_CELEBRATE,
                    3,
                    1.2F);
            level.sendParticles(
                    ParticleTypes.ANGRY_VILLAGER,
                    mob.getX(),
                    mob.getEyeY() + 0.6,
                    mob.getZ(),
                    4,
                    0.2,
                    0.1,
                    0.2,
                    0);
            mob.setAttached(POST, new Post(post.lever, true));
        }

        private void runTo(BlockPos pos) {
            if (windup > 0) stop();
            if (--retry <= 0) {
                // The usual one-block tolerance would leave the scout beside the lever.
                mob.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0.8);
                retry = 10;
            }
            boolean running = !mob.getNavigation().isDone() && mob.onGround();
            if (running != mob.isSprinting()) mob.setSprinting(running);
            if (running && mob.tickCount % 5 == 0)
                mob.playSound(SoundEvents.STONE_STEP, 2.5F, 1.2F);
        }

        private void blow(BlockPos pos) {
            if (windup++ == 0) {
                mob.getNavigation().stop();
                mob.setSprinting(false);
                if (mob.getMainHandItem().is(Items.GOAT_HORN))
                    mob.startUsingItem(InteractionHand.MAIN_HAND);
            }
            if (windup % 4 == 0)
                level.sendParticles(
                        ParticleTypes.FLAME,
                        mob.getX(),
                        mob.getEyeY() + 0.4,
                        mob.getZ(),
                        3,
                        0.18,
                        0.12,
                        0.18,
                        0.02);
            if (windup < windupTicks) return;

            forget(mob);
            mob.swing(InteractionHand.MAIN_HAND);
            mob.playSound(SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(), 5, 1);
            level.sendParticles(
                    ParticleTypes.SONIC_BOOM,
                    mob.getX(),
                    mob.getEyeY() + 0.5,
                    mob.getZ(),
                    1,
                    0,
                    0,
                    0,
                    0);
            BlockState state = level.getBlockState(pos);
            ((LeverBlock) state.getBlock()).pull(state, level, pos, null);
        }
    }
}
