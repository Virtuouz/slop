package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.pillar.Pillars;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Looks for somewhere to rise. */
final class RisingPlaces {
    private static final int TRIES = 64;
    // How much higher or lower than she is a place may be.
    private static final double HEIGHT = 6;

    private RisingPlaces() {}

    /**
     * One such place.
     *
     * @param share how large her pool can be there
     */
    record Spot(Vec3 at, float share, int ground) {}

    /**
     * How much ground a place needs.
     *
     * @param radius all of it solid and dry this far around
     * @param step with at most this much difference in height
     */
    private record Ground(double radius, int step) {}

    // Looked for in this order: 9 blocks wide and flat, 7 wide, 5 wide.
    private static final List<Ground> GROUNDS =
            List.of(new Ground(4.5, 0), new Ground(3.5, 1), new Ground(2.5, 2));
    // Where it isn't all flat, at least this far around her is.
    private static final double FLAT = 1.5;
    // How far her pool reaches at full size.
    private static final double POOL_REACH = 4;

    /**
     * One of them, or null: far enough from all players, in sight of one, and on the best ground
     * there is within reach.
     */
    @Nullable
    static Spot find(
            Boss boss,
            TeleportAttack.Numbers settings,
            List<ServerPlayer> fighters,
            List<Vec3> taken,
            double apart) {
        if (fighters.isEmpty()) {
            return null;
        }
        ServerLevel level = (ServerLevel) boss.level();
        Vec3 home = boss.home() == null ? boss.position() : boss.home();
        for (int number = 0; number < GROUNDS.size(); number++) {
            for (int i = 0; i < TRIES; i++) {
                ServerPlayer from = fighters.get(boss.getRandom().nextInt(fighters.size()));
                double angle = boss.getRandom().nextDouble() * Math.PI * 2;
                double away =
                        settings.minDistance()
                                + boss.getRandom().nextDouble()
                                        * (settings.maxDistance() - settings.minDistance());
                Vec3 aim = from.position().add(away * Math.cos(angle), 0, away * Math.sin(angle));
                // From about the player's height, and in the middle of a block.
                Vec3 place =
                        Pillars.ground(
                                level,
                                new Vec3(Math.floor(aim.x) + 0.5, aim.y, Math.floor(aim.z) + 0.5));
                if (place == null
                        || Math.abs(place.y - boss.getY()) > HEIGHT
                        || across(place, home) > settings.arenaRadius()
                        || taken.stream().anyMatch(other -> across(place, other) < apart)) {
                    continue;
                }
                double nearest =
                        fighters.stream()
                                .mapToDouble(p -> across(place, p.position()))
                                .min()
                                .orElse(0);
                if (nearest < settings.minDistance() || nearest > settings.maxDistance()) {
                    continue;
                }
                float share = fits(boss, place, GROUNDS.get(number));
                if (share > 0 && seen(level, from, place.add(0, boss.getBbHeight() * 0.75, 0))) {
                    return new Spot(place, share, number);
                }
            }
        }
        return null;
    }

    static double across(Vec3 from, Vec3 to) {
        return from.subtract(to).horizontalDistance();
    }

    /**
     * The size her pool can have here, or 0 if the ground won't do: every column needs solid ground
     * near the height of her feet, so never a drop, and no lava or water; and she needs room.
     */
    private static float fits(Boss boss, Vec3 feet, Ground need) {
        ServerLevel level = (ServerLevel) boss.level();
        double radius = need.radius() * boss.getScale();
        int reach = (int) Math.ceil(radius);
        BlockPos middle = BlockPos.containing(feet.x, feet.y + 0.5, feet.z);
        int low = 0;
        int high = 0;
        double uneven = Double.MAX_VALUE;
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                if (x * x + z * z > radius * radius) {
                    continue;
                }
                Integer height = height(level, middle.offset(x, 0, z), need.step());
                if (height == null) {
                    return 0;
                }
                low = Math.min(low, height);
                high = Math.max(high, height);
                if (height != 0) {
                    uneven = Math.min(uneven, Math.sqrt(x * x + z * z));
                }
            }
        }
        AABB room = boss.getType().getDimensions().scale(boss.getScale()).makeBoundingBox(feet);
        if (high - low > need.step()
                || uneven <= FLAT * boss.getScale()
                || !level.noCollision(room)) {
            return 0;
        }
        // Clear of the steps.
        double flat = Math.min(uneven, need.radius() * boss.getScale()) / boss.getScale();
        return (float) Math.clamp(flat / POOL_REACH, 0.5, 1);
    }

    /** How far the ground of a column is above her feet, at most a step, or null if unfit. */
    @Nullable
    private static Integer height(ServerLevel level, BlockPos feet, int step) {
        if (!level.isLoaded(feet)) {
            return null;
        }
        for (int dy = step; dy >= -step; dy--) {
            BlockPos at = feet.above(dy);
            BlockPos below = at.below();
            if (!level.getFluidState(at).isEmpty() || !level.getFluidState(below).isEmpty()) {
                return null;
            }
            if (level.getBlockState(at).getCollisionShape(level, at).isEmpty()
                    && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                return dy;
            }
        }
        return null;
    }

    private static boolean seen(ServerLevel level, ServerPlayer player, Vec3 at) {
        return level.clip(
                                new ClipContext(
                                        player.getEyePosition(),
                                        at,
                                        ClipContext.Block.VISUAL,
                                        ClipContext.Fluid.NONE,
                                        player))
                        .getType()
                == HitResult.Type.MISS;
    }
}
