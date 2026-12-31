package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.Step;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What holds for an attack's step on the server and in the player's game alike. */
public final class Steps {
    /** The room left to whoever is in the way. */
    public static final double GAP = 0.1;

    // How finely a movement is cut short at an edge, as the game does it for sneaking.
    private static final double FINE = 0.05;

    private static final double HAIR = 1.0E-3;

    /**
     * Bound the work of checking a position reported by a client. The game itself refuses a message
     * that moves a player by more than 10 blocks, or 17 in flight. Without a limit, a place far
     * away had the server look at the ground every 0.05 blocks of the way back.
     */
    public static final double REACH = 16;

    /** What walking and jumping may add, in blocks a tick at the usual speed. */
    private static final double WALKING = 0.3;

    private static final double USUAL_SPEED = 0.1;
    private static final double LENIENCE = 1;

    private Steps() {}

    /** Whether a step may carry the player now. The ground under them is asked for apart. */
    public static boolean may(Player player) {
        return player.isAlive()
                && !player.isSpectator()
                && !player.isSleeping()
                && !player.isPassenger()
                && !player.isFallFlying()
                && !player.isAutoSpinAttack()
                && !player.isSwimming()
                && !player.onClimbable()
                && !player.getAbilities().flying;
    }

    /** Whether a step can be this long at all, seen from above. What isn't a number is none. */
    public static boolean reaches(Vec3 move) {
        return Math.abs(move.x) <= REACH && Math.abs(move.z) <= REACH;
    }

    /**
     * Cuts an authored movement short where the ground ends.
     *
     * @param lowest ground below this height counts as none
     */
    public static Vec3 stayUp(Entity entity, Vec3 move, double lowest) {
        return supported(
                move,
                new Ground() {
                    @Override
                    public boolean here() {
                        return stands(entity, lowest);
                    }

                    @Override
                    public boolean at(double x, double z) {
                        return stands(entity, x, z, lowest);
                    }
                });
    }

    /** The same over any ground. It is asked 3 times for each 0.05 blocks of the reach at most. */
    public static Vec3 stayUp(Vec3 move, Ground ground) {
        if (!reaches(move)) {
            // Looked at before the ground is: the way back from there is as long as the move.
            return new Vec3(0, move.y, 0);
        }
        return supported(move, ground);
    }

    private static Vec3 supported(Vec3 move, Ground ground) {
        // Who is over the edge already isn't held in the air.
        if (ground.at(move.x, move.z) || !ground.here()) {
            return move;
        }
        double x = move.x;
        double z = move.z;
        while (x != 0 && !ground.at(x, 0)) {
            x = less(x);
        }
        while (z != 0 && !ground.at(0, z)) {
            z = less(z);
        }
        while (x != 0 && z != 0 && !ground.at(x, z)) {
            x = less(x);
            z = less(z);
        }
        return new Vec3(x, move.y, z);
    }

    /** What a body could stand on. */
    public interface Ground {
        /** Whether it stands now. */
        boolean here();

        /** Whether it would, moved by so much. */
        boolean at(double x, double z);
    }

    private static double less(double move) {
        return Math.abs(move) <= FINE ? 0 : move - Math.signum(move) * FINE;
    }

    private static boolean stands(Entity entity, double lowest) {
        return stands(entity, entity.getBoundingBox(), 0, 0, lowest);
    }

    /** A hair is left. Else a body on the very edge might count as over it in the next tick. */
    private static boolean stands(Entity entity, double x, double z, double lowest) {
        return stands(entity, entity.getBoundingBox().deflate(HAIR, 0, HAIR), x, z, lowest);
    }

    private static boolean stands(Entity entity, AABB box, double x, double z, double lowest) {
        double top = Math.max(box.minY, lowest + FINE);
        AABB under = new AABB(box.minX + x, lowest, box.minZ + z, box.maxX + x, top, box.maxZ + z);
        return !entity.level().noCollision(entity, under) && !lava(entity, under);
    }

    /** Lava on the ground, or in a hollow no deeper than a step, is nothing to stand on. */
    private static boolean lava(Entity entity, AABB under) {
        AABB feet = under.setMaxY(under.maxY + FINE).deflate(HAIR, 0, HAIR);
        for (BlockPos at :
                BlockPos.betweenClosed(
                        BlockPos.containing(feet.minX, feet.minY, feet.minZ),
                        BlockPos.containing(feet.maxX, feet.maxY, feet.maxZ))) {
            FluidState fluid = entity.level().getFluidState(at);
            if (fluid.is(FluidTags.LAVA)
                    && at.getY() + fluid.getHeight(entity.level(), at) > feet.minY) {
                return true;
            }
        }
        return false;
    }

    /** Cuts a movement short in front of whoever stands in the way. */
    public static Vec3 stopBeforeOthers(Player player, Vec3 move) {
        AABB own = player.getBoundingBox();
        List<AABB> others =
                player
                        .level()
                        .getEntities(
                                player,
                                own.expandTowards(move.x, 0, move.z).inflate(GAP, 0, GAP),
                                entity -> inTheWay(player, entity))
                        .stream()
                        .map(Entity::getBoundingBox)
                        .toList();
        return stopBefore(own, player.position(), move, others);
    }

    /**
     * The same for a body of any kind.
     *
     * @param own the body's box
     * @param from where its feet are
     * @param others the boxes of those beside its way. Up and down they aren't looked at any more
     */
    public static Vec3 stopBefore(AABB own, Vec3 from, Vec3 move, List<AABB> others) {
        return stopBefore(own, from, move, others, GAP);
    }

    /**
     * The same with a gap of one's own choosing.
     *
     * @param gap how much room is left to them
     */
    public static Vec3 stopBefore(AABB own, Vec3 from, Vec3 move, List<AABB> others, double gap) {
        double length = move.horizontalDistance();
        if (length < 1.0E-6) {
            return move;
        }
        Vec3 flat = new Vec3(move.x, 0, move.z);
        double part = 1;
        for (AABB box : others) {
            // Where the body's middle can't go, seen from above.
            AABB taken =
                    new AABB(box.minX, from.y - 1, box.minZ, box.maxX, from.y + 1, box.maxZ)
                            .inflate(own.getXsize() / 2 + gap, 0, own.getZsize() / 2 + gap);
            if (taken.contains(from)) {
                // Past somebody or away from them is free.
                Vec3 there = box.getCenter().subtract(from).multiply(1, 0, 1).normalize();
                if (there.dot(flat) > 0.3 * length) {
                    return new Vec3(0, move.y, 0);
                }
                continue;
            }
            Optional<Vec3> met = taken.clip(from, from.add(flat));
            if (met.isPresent()) {
                part = Math.min(part, met.get().distanceTo(from) / length);
            }
        }
        return new Vec3(move.x * part, move.y, move.z * part);
    }

    /** Whether a step stops before this one. Its own pets let a body through. */
    public static boolean inTheWay(LivingEntity body, Entity other) {
        return stands(body, other)
                && !(other instanceof OwnableEntity pet
                        && body.getUUID().equals(pet.getOwnerUUID()));
    }

    /**
     * Whether a body may hurt this one, as far as both sides of the line know: no ally, and no
     * player whom the teams protect.
     */
    public static boolean foe(LivingEntity body, Entity other) {
        if (body.isAlliedTo(other)) {
            return false;
        }
        // Only the server knows this one. A player's game is put right by its word.
        if (other instanceof Player
                && body.getServer() != null
                && !body.getServer().isPvpAllowed()) {
            return false;
        }
        return !(body instanceof Player player && other instanceof Player friend)
                || player.canHarmPlayer(friend);
    }

    /** Whether this is somebody whom a body can't stand in. */
    public static boolean stands(LivingEntity body, Entity other) {
        if (other instanceof EnderDragonPart || EnemyHitboxes.is(other)) {
            return true;
        }
        return (other instanceof Mob || other instanceof Player)
                && other.isAlive()
                && !other.isSpectator()
                && !body.isPassengerOfSameVehicle(other);
    }

    /**
     * Whether someone can be here who took this step, give or take what they walked meanwhile. Up
     * and down don't count.
     *
     * @param from where they were as the swing began
     * @param way where the step goes, one block long
     * @param ticks how long ago that was, with the time messages take
     * @param speed their movement speed
     */
    public static boolean fits(
            Step step, Vec3 from, Vec3 way, Vec3 at, double ticks, double speed) {
        Vec3 moved = at.subtract(from).multiply(1, 0, 1);
        double along = Math.clamp(moved.dot(way), 0, step.distance());
        double walked = WALKING * ticks * Math.max(1, speed / USUAL_SPEED) + LENIENCE;
        return moved.subtract(way.scale(along)).length() <= walked;
    }
}
