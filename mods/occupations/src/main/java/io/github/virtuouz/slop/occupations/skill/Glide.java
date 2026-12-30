package io.github.virtuouz.slop.occupations.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.occupations.mixin.EntityAccessor;
import java.util.EnumSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One approach from a ledge. The landing point is fixed at takeoff. */
record Glide(int hornTicks) implements Skill {
    static final MapCodec<Glide> CODEC =
            Codec.intRange(10, 100)
                    .optionalFieldOf("horn_ticks", 20)
                    .xmap(Glide::new, Glide::hornTicks);
    private static final AttachmentType<Fight> FLIGHTS = Fight.counter("flights");
    private static final int FALL_FLYING = 7;

    @Override
    public Type type() {
        return Type.GLIDE;
    }

    @Override
    public Runnable start(Mob mob) {
        return Fight.start(mob, FLIGHTS, new Approach(mob));
    }

    private final class Approach extends Goal {
        private final Mob mob;
        private final Level level;
        private Player target;
        private Vec3 landing;
        private int waiting;
        private int hop;
        private boolean launched;
        private boolean done;

        Approach(Mob mob) {
            this.mob = mob;
            level = mob.level();
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            if (mob.isFallFlying() && mob.hasAttached(FLIGHTS)) {
                return true;
            }
            if (!(mob.getTarget() instanceof Player player) || !Fight.ready(mob, FLIGHTS, 1)) {
                return false;
            }
            target = player;
            return canLaunch() && route();
        }

        private boolean canLaunch() {
            ItemStack wings = mob.getItemBySlot(EquipmentSlot.CHEST);
            return mob.onGround()
                    && !mob.isPassenger()
                    && !mob.isInWater()
                    && wings.is(Items.ELYTRA)
                    && ElytraItem.isFlyEnabled(wings)
                    && wings.getMaxDamage() - wings.getDamageValue() > 6
                    && Fight.fighting(mob, target)
                    && mob.hasLineOfSight(target);
        }

        private boolean route() {
            double drop = mob.getY() - target.getY();
            Vec3 across = target.position().subtract(mob.position()).multiply(1, 0, 1);
            double distance = across.horizontalDistance();
            if (drop < 2 || drop > 12 || distance < 3 || distance > 18) {
                return false;
            }
            Vec3 direction = across.normalize();
            landing = target.position().subtract(direction.scale(1.2));
            BlockPos floor = BlockPos.containing(landing.add(0, -0.1, 0));
            if (!level.getBlockState(floor).isCollisionShapeFullBlock(level, floor)
                    || !level.getWorldBorder().isWithinBounds(floor)) {
                return false;
            }

            // Leave room for the short hop that opens the wings.
            Vec3 crest = direction.scale(1.1).add(0, 0.55, 0);
            Vec3 end = landing.subtract(mob.position());
            for (int i = 0; i <= 40; i++) {
                Vec3 step = i < 4 ? crest.scale(i / 4.0) : crest.lerp(end, (i - 4) / 36.0);
                AABB box = mob.getBoundingBox().move(step).deflate(0.01);
                if (level.getBlockCollisions(mob, box).iterator().hasNext()
                        || level.containsAnyLiquid(box)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public void start() {
            done = false;
            mob.getNavigation().stop();
            launched = mob.isFallFlying();
            if (launched) {
                // After a reload, land below instead of looking for a new target.
                landing = mob.position().add(0, -1, 0);
            } else {
                waiting = hornTicks;
                mob.playSound(SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(), 2, 1);
            }
        }

        @Override
        public boolean canContinueToUse() {
            return !done && (!launched || !mob.onGround());
        }

        @Override
        public void tick() {
            if (done) {
                return;
            }
            if (!launched) {
                if (!canLaunch()) {
                    done = true;
                    return;
                }
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(target, 45, 30);
                if (--waiting > 0) {
                    return;
                }
                if (!route()) {
                    done = true;
                    return;
                }
                Fight.spend(mob, FLIGHTS, 0);
                launched = true;
                hop = 2;
                mob.setDeltaMovement(
                        landing.subtract(mob.position())
                                .multiply(1, 0, 1)
                                .normalize()
                                .scale(0.34)
                                .add(0, 0.25, 0));
                return;
            }
            if (mob.onGround() || mob.isInWater() || mob.isPassenger()) {
                done = true;
                return;
            }
            // Clear the lip before descending, even on a steep approach.
            if (hop > 0) {
                hop--;
                mob.setDeltaMovement(
                        landing.subtract(mob.position())
                                .multiply(1, 0, 1)
                                .normalize()
                                .scale(0.36)
                                .add(0, 0.12, 0));
                return;
            }
            ((EntityAccessor) mob).slop_occupations$setFlag(FALL_FLYING, true);
            Vec3 remaining = landing.subtract(mob.position());
            double distance = remaining.horizontalDistance();
            double speed = Math.min(0.36, distance / 3);
            // Always descend, even if the target goes away. Vanilla elytra physics handles the
            // fall.
            double sink = Mth.clamp(-remaining.y * speed / Math.max(0.1, distance), 0.09, 0.32);
            Vec3 forward = remaining.multiply(1, 0, 1).normalize();
            mob.setDeltaMovement(forward.scale(speed).add(0, -sink, 0));
            if (distance > 0.3) {
                mob.setYRot((float) Math.toDegrees(Math.atan2(-forward.x, forward.z)));
                mob.getLookControl().setLookAt(landing.add(0, 1, 0));
            }
        }

        @Override
        public void stop() {
            target = null;
        }
    }
}
