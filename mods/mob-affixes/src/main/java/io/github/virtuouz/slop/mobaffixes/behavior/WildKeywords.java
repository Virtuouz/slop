package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Keywords for spiders, endermen, witches, slimes and magma cubes. */
final class WildKeywords {
    private static final int AURA_SCAN_TICKS = 20;

    private WildKeywords() {}

    static void register() {
        Behaviors.add(
                Keywords.BROODMOTHER,
                new Behavior() {
                    @Override
                    public void tick(Mob mob, Values values) {
                        callBrood(mob, values);
                    }
                });
        Behaviors.add(
                Keywords.WEBS,
                new Behavior() {
                    @Override
                    public void onHit(Hit hit, Values values) {
                        web(hit, values);
                    }
                });
        Behaviors.add(
                Keywords.WARPED,
                new Behavior() {
                    @Override
                    public void onHit(Hit hit, Values values) {
                        if (!hit.blocked()
                                && hit.target() instanceof ServerPlayer player
                                && Effects.canAffect(player)) {
                            warp(player, values.get("range"));
                        }
                    }
                });
        Behaviors.add(Keywords.DREAD, HitKeywords.debuff(MobEffects.DARKNESS));
        Behaviors.add(
                Keywords.PLAGUED,
                new Behavior() {
                    @Override
                    public void tick(Mob mob, Values values) {
                        plague(mob, values);
                    }
                });
        Behaviors.add(
                Keywords.COVEN,
                new Behavior() {
                    @Override
                    public void tick(Mob mob, Values values) {
                        healCoven(mob, values);
                    }
                });
        // Slimes and magma cubes only attack by touching.
        Behaviors.add(Keywords.ACIDIC, HitKeywords.debuff(MobEffects.WEAKNESS));
        Behaviors.add(Keywords.OOZE, HitKeywords.debuff(MobEffects.MOVEMENT_SLOWDOWN));
    }

    private static void callBrood(Mob mob, Values values) {
        String timer = values.keyword().id();
        LivingEntity target = mob.getTarget();
        if (target == null
                || !Cooldowns.ready(mob, timer)
                || target.level() != mob.level()
                || !Effects.canAffect(target)
                || mob.distanceTo(target) > mob.getAttributeValue(Attributes.FOLLOW_RANGE)
                || !mob.hasLineOfSight(target)) {
            return;
        }
        if (!Summons.call(
                        mob,
                        EntityType.CAVE_SPIDER,
                        values.whole("count"),
                        values.whole("max"),
                        spider -> {})
                .isEmpty()) {
            Cooldowns.start(mob, timer, values.ticks("cooldown_seconds"));
            mob.playSound(SoundEvents.SPIDER_AMBIENT, 2, 0.6F);
        }
    }

    private static void web(Hit hit, Values values) {
        Mob mob = hit.mob();
        LivingEntity target = hit.target();
        String timer = values.keyword().id();
        if (!hit.blocked()
                && Effects.canAffect(target)
                && Cooldowns.ready(mob, timer)
                && TemporaryWebs.place(
                        (ServerLevel) target.level(),
                        target.blockPosition(),
                        values.ticks("web_seconds"))) {
            Cooldowns.start(mob, timer, values.ticks("cooldown_seconds"));
            target.playSound(SoundEvents.COBWEB_PLACE, 1, 1);
        }
    }

    /** Moves the player to a random safe spot in range, or leaves them if there is none. */
    private static void warp(ServerPlayer player, double range) {
        ServerLevel level = player.serverLevel();
        BlockPos start = player.blockPosition();
        int reach = (int) range;
        Vec3 from = player.position();
        List<Vec3> spots = new ArrayList<>();
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        start.offset(-reach, -reach, -reach), start.offset(reach, reach, reach))) {
            Vec3 spot = Vec3.atBottomCenterOf(pos);
            if ((pos.getX() != start.getX() || pos.getZ() != start.getZ())
                    && spot.distanceToSqr(from) <= range * range) {
                spots.add(spot);
            }
        }
        Util.shuffle(spots, player.getRandom());
        for (Vec3 spot : spots) {
            if (isSafe(level, player, spot)) {
                player.stopRiding();
                player.teleportTo(spot.x, spot.y, spot.z);
                player.resetFallDistance();
                showWarp(level, from);
                showWarp(level, spot);
                return;
            }
        }
    }

    private static boolean isSafe(ServerLevel level, ServerPlayer player, Vec3 spot) {
        BlockPos feet = BlockPos.containing(spot);
        BlockPos floor = feet.below();
        if (!level.isInWorldBounds(feet) || !level.isLoaded(feet)) {
            return false;
        }
        BlockState ground = level.getBlockState(floor);
        if (!ground.isFaceSturdy(level, floor, Direction.UP) || ground.is(Blocks.MAGMA_BLOCK)) {
            return false;
        }
        AABB room = player.getDimensions(Pose.STANDING).makeBoundingBox(spot);
        return level.noCollision(player, room)
                && BlockPos.betweenClosedStream(room.deflate(1.0E-6))
                        .map(level::getBlockState)
                        .noneMatch(state ->
                                !state.getFluidState().isEmpty() || state.is(BlockTags.FIRE));
    }

    private static void showWarp(ServerLevel level, Vec3 spot) {
        level.sendParticles(ParticleTypes.PORTAL, spot.x, spot.y + 1, spot.z, 32, .3, .8, .3, .5);
        level.playSound(
                null,
                spot.x,
                spot.y,
                spot.z,
                SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE,
                1,
                1);
    }

    private static void plague(Mob mob, Values values) {
        if (!Cooldowns.use(mob, values.keyword().id(), AURA_SCAN_TICKS)) {
            return;
        }
        double range = values.get("range");
        for (ServerPlayer player : Effects.playersNear(mob, range)) {
            Effects.give(
                    player, MobEffects.POISON, AURA_SCAN_TICKS * 2, values.whole("level"), mob);
        }
        ((ServerLevel) mob.level())
                .sendParticles(
                        ParticleTypes.WITCH,
                        mob.getX(),
                        mob.getY() + 0.2,
                        mob.getZ(),
                        16,
                        range / 2,
                        0.2,
                        range / 2,
                        0);
    }

    private static void healCoven(Mob mob, Values values) {
        if (!Cooldowns.every(mob, values.keyword().id(), values.ticks("interval_seconds"))) {
            return;
        }
        ServerLevel level = (ServerLevel) mob.level();
        for (Mob ally : Effects.alliesNear(mob, values.get("range"))) {
            if (ally.getHealth() < ally.getMaxHealth()) {
                ally.heal(Fight.flatHeal(ally, values.get("heal")));
                level.sendParticles(
                        ParticleTypes.HEART,
                        ally.getX(),
                        ally.getY(1),
                        ally.getZ(),
                        4,
                        .3,
                        .2,
                        .3,
                        0);
            }
        }
    }
}
