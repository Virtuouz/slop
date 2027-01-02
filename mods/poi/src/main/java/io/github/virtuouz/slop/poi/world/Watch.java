package io.github.virtuouz.slop.poi.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.mixin.MobGoalsAccessor;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What a mob of a place does while it has nobody to fight. It is saved with the mob.
 *
 * @param at where the place put it
 * @param facing where it looks from there
 */
public record Watch(BlockPos at, Direction facing, Canvas.Duty duty) {
    private static final Codec<Canvas.Duty> DUTY =
            Codec.STRING.comapFlatMap(
                    name -> {
                        for (Canvas.Duty duty : Canvas.Duty.values()) {
                            if (duty.name().toLowerCase(Locale.ROOT).equals(name)) {
                                return DataResult.success(duty);
                            }
                        }
                        return DataResult.error(() -> "no duty " + name);
                    },
                    duty -> duty.name().toLowerCase(Locale.ROOT));

    private static final Codec<Watch> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    BlockPos.CODEC.fieldOf("at").forGetter(Watch::at),
                                    Direction.CODEC.fieldOf("facing").forGetter(Watch::facing),
                                    DUTY.fieldOf("duty").forGetter(Watch::duty))
                            .apply(i, Watch::new));

    private static final AttachmentType<Watch> TYPE =
            AttachmentRegistry.create(
                    ResourceLocation.fromNamespaceAndPath(SlopPoi.MOD_ID, "watch"),
                    builder -> builder.persistent(CODEC));

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && mob.hasAttached(TYPE)) {
                // Before its strolling, behind everything it does to an enemy.
                ((MobGoalsAccessor) mob).slop_poi$goals().addGoal(4, new Keep(mob));
            }
        });
    }

    static void set(Mob mob, Watch watch) {
        mob.setAttached(TYPE, watch);
    }

    static Optional<Watch> of(Mob mob) {
        return Optional.ofNullable(mob.getAttached(TYPE));
    }

    /** Whether one of them is held by the other's side. Players may do as they like. */
    public static boolean truce(LivingEntity attacker, LivingEntity target) {
        return attacker instanceof Mob && (held(attacker) || held(target));
    }

    private static boolean held(LivingEntity entity) {
        Watch watch = entity instanceof Mob ? entity.getAttached(TYPE) : null;
        return watch != null && watch.duty == Canvas.Duty.CAPTIVE;
    }

    /** Keeps the other reasons to walk about out as long as there is no enemy. */
    private static final class Keep extends Goal {
        /** How far one walks in its room, in blocks. */
        private static final int FAR = 5;

        private final Mob mob;
        private int wait;

        Keep(Mob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return mob.getTarget() == null && mob.hasAttached(TYPE) && !mob.isPassenger();
        }

        @Override
        public void start() {
            wait = 20 + mob.getRandom().nextInt(100);
        }

        @Override
        public void tick() {
            if (--wait > 0) {
                return;
            }
            Watch watch = mob.getAttached(TYPE);
            if (watch == null) {
                return;
            }
            if (watch.duty == Canvas.Duty.ROOM) {
                wait = reducedTickDelay(100 + mob.getRandom().nextInt(200));
                for (int tries = 0; tries < 4 && !stroll(watch); tries++) {}
                return;
            }
            wait = reducedTickDelay(20);
            Vec3 post = Vec3.atBottomCenterOf(watch.at);
            if (mob.position().distanceToSqr(post) > 0.5) {
                if (mob.getNavigation().isDone()) {
                    mob.getNavigation().moveTo(post.x, post.y, post.z, 0, 0.8);
                }
            } else if (watch.duty == Canvas.Duty.POST) {
                Vec3 ahead =
                        mob.getEyePosition()
                                .add(Vec3.atLowerCornerOf(watch.facing.getNormal()).scale(8));
                mob.getLookControl().setLookAt(ahead.x, ahead.y, ahead.z);
            }
        }

        /**
         * To somewhere near its first place, if the whole way there is on the floor. From there it
         * has to see that place: a guard who strolled next door didn't notice who came into its own
         * room.
         */
        private boolean stroll(Watch watch) {
            BlockPos to =
                    watch.at.offset(
                            mob.getRandom().nextInt(2 * FAR + 1) - FAR,
                            0,
                            mob.getRandom().nextInt(2 * FAR + 1) - FAR);
            if (!sees(to, watch.at)) {
                return false;
            }
            Path path = mob.getNavigation().createPath(to, 0);
            if (path == null || !path.canReach()) {
                return false;
            }
            for (int i = 1; i < path.getNodeCount(); i++) {
                if (path.getNode(i).y != watch.at.getY()) {
                    return false;
                }
            }
            return mob.getNavigation().moveTo(path, 0.7);
        }

        private boolean sees(BlockPos from, BlockPos to) {
            Vec3 up = new Vec3(0, mob.getEyeHeight(), 0);
            return mob.level()
                            .clip(
                                    new ClipContext(
                                            Vec3.atBottomCenterOf(from).add(up),
                                            Vec3.atBottomCenterOf(to).add(up),
                                            ClipContext.Block.COLLIDER,
                                            ClipContext.Fluid.NONE,
                                            mob))
                            .getType()
                    == HitResult.Type.MISS;
        }
    }
}
