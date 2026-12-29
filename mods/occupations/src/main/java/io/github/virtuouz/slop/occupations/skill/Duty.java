package io.github.virtuouz.slop.occupations.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Idle piglins watch the approach or work at the block beside them. */
record Duty(Optional<TagKey<Block>> station, int period, int pitch) implements Skill {
    static final MapCodec<Duty> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TagKey.codec(Registries.BLOCK)
                                            .optionalFieldOf("station")
                                            .forGetter(Duty::station),
                                    Codec.intRange(10, 200)
                                            .optionalFieldOf("period_ticks", 40)
                                            .forGetter(Duty::period),
                                    Codec.intRange(-60, 60)
                                            .optionalFieldOf("pitch", 0)
                                            .forGetter(Duty::pitch))
                            .apply(i, Duty::new));

    @Override
    public Type type() {
        return Type.DUTY;
    }

    @Override
    public Runnable start(Mob mob) {
        if (!(mob instanceof Piglin piglin)) return () -> {};
        return Goals.add(
                Goals.actions(mob),
                4,
                new Goal() {
                    private float facing;
                    private BlockPos work;

                    @Override
                    public boolean canUse() {
                        return piglin.getTarget() == null
                                && piglin.getBrain().isActive(Activity.IDLE)
                                && !piglin.isInWater()
                                && !piglin.isOnFire();
                    }

                    @Override
                    public void start() {
                        facing = piglin.getYRot();
                        work = beside(piglin);
                    }

                    @Override
                    public boolean requiresUpdateEveryTick() {
                        return true;
                    }

                    @Override
                    public void tick() {
                        if (!canUse()) return;
                        piglin.getNavigation().stop();
                        piglin.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                        int time = piglin.tickCount + piglin.getId();
                        if (time % period == 0) {
                            work = beside(piglin);
                            if (work != null) piglin.swing(InteractionHand.MAIN_HAND);
                        }
                        float turn = time / period % 2 == 0 ? 35 : -35;
                        Vec3 at =
                                work == null
                                        ? piglin.getEyePosition()
                                                .add(
                                                        Vec3.directionFromRotation(
                                                                        pitch, facing + turn)
                                                                .scale(5))
                                        : work.getCenter();
                        piglin.getLookControl().setLookAt(at.x, at.y, at.z, 6, 55);
                    }
                });
    }

    private BlockPos beside(Piglin piglin) {
        if (station.isPresent()) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos pos = piglin.blockPosition().relative(side);
                if (piglin.level().getBlockState(pos).is(station.get())) return pos;
            }
        }
        return null;
    }
}
