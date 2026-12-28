package io.github.virtuouz.slop.bosses.attack;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.core.api.combat.Downed;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a boss knows when it chooses an attack, for a {@link Measure}. It is made for one choice,
 * and finds out only what is asked.
 */
public final class Surroundings {
    private static final int WAYS = 8;

    /** Over its feet, so that a step in the ground is no wall. */
    private static final double KNEE = 1.5;

    private final Boss boss;
    private final Watch watch;
    @Nullable private final LivingEntity target;
    private final String last;
    @Nullable private List<ServerPlayer> standing;
    private final List<ServerPlayer> down = new ArrayList<>();
    private final Map<ServerPlayer, Boolean> sight = new HashMap<>();

    /**
     * @param target whom the next attack is for
     * @param last the attack before it, or empty
     */
    Surroundings(Boss boss, Watch watch, @Nullable LivingEntity target, String last) {
        this.boss = boss;
        this.watch = watch;
        this.target = target;
        this.last = last;
    }

    public Boss boss() {
        return boss;
    }

    @Nullable
    public LivingEntity target() {
        return target;
    }

    /** The attack that came last, or empty. */
    public String last() {
        return last;
    }

    /** Whether attacks of this sort are held back at the moment. */
    public boolean heldBack(String sort) {
        return boss.attacks() != null && boss.attacks().isHeldBack(sort);
    }

    /** Those in the fight and within its range who aren't down. */
    public List<ServerPlayer> standing() {
        if (standing == null) {
            standing = new ArrayList<>();
            double range = boss.settings().calmRange();
            for (ServerPlayer player : boss.fight().picks(boss, range, Fight.Pick.ALL)) {
                (Downed.is(player) ? down : standing).add(player);
            }
        }
        return standing;
    }

    /** Those in the fight who lie on the ground. */
    public List<ServerPlayer> down() {
        standing();
        return down;
    }

    /** Whether nothing solid is between them. */
    public boolean sees(ServerPlayer player) {
        return sight.computeIfAbsent(player, boss::hasLineOfSight);
    }

    /** Whether they ate, drank or were healed a good deal at once. For a measure that watches. */
    public boolean healed(ServerPlayer player, double seconds) {
        return watch.healed(player, since(seconds));
    }

    /** Whether they aimed, or hit the boss with a projectile. For a measure that watches. */
    public boolean shot(ServerPlayer player, double seconds) {
        return watch.shot(player, since(seconds));
    }

    private long since(double seconds) {
        // Looks aren't made in every tick.
        return boss.level().getGameTime() - Math.round(seconds * 20) - Watch.LOOK_TICKS;
    }

    /**
     * How open it is about the boss.
     *
     * @return 1 if there is no wall within the reach in any direction, and 0 if it is walled in
     */
    double space(double reach) {
        Vec3 from = boss.position().add(0, KNEE, 0);
        double free = 0;
        for (int i = 0; i < WAYS; i++) {
            float angle = Mth.TWO_PI * i / WAYS;
            Vec3 to = from.add(Mth.cos(angle) * reach, 0, Mth.sin(angle) * reach);
            free +=
                    boss.level()
                            .clip(
                                    new ClipContext(
                                            from,
                                            to,
                                            ClipContext.Block.COLLIDER,
                                            ClipContext.Fluid.NONE,
                                            boss))
                            .getLocation()
                            .distanceTo(from);
        }
        return free / (WAYS * reach);
    }
}
