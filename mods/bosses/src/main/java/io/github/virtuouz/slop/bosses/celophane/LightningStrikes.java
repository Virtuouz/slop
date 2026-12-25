package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.bolt.Bolt;
import io.github.virtuouz.slop.bosses.bolt.BoltSpec;
import io.github.virtuouz.slop.bosses.bolt.Bolts;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.config.LightningSettings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.fight.Fight;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Her quick attack: a hand goes up, a ring shows on the ground, the hand snaps down and lightning
 * strikes there. One at a time at first, later several in a row at where players are heading, and
 * never two waiting for the same player. Whether it is its turn is for {@link CelophaneFight}.
 */
public final class LightningStrikes {
    // From the start of her animation until players see the hand come down, in ticks.
    private static final int SNAP = 16;
    // The animation, a little longer than to the snap.
    private static final int CLIP = 18;
    // How fast she turns to where she strikes, in degrees a tick: round in a warning's time.
    private static final float TURN = 12;
    // How long she keeps looking there after the strike.
    private static final int LOOKS_ON = 6;
    // A step this long in one tick is not running, so nobody is led by it.
    private static final double JUMP = 1.5;

    @Nullable private LightningSettings override;
    // Those not struck yet, by the player each was aimed at.
    private final Map<UUID, Bolt> pending = new HashMap<>();
    // Where each was a tick ago, and how far they came since the one before.
    private final Map<UUID, Vec3> last = new HashMap<>();
    private final Map<UUID, Vec3> heading = new HashMap<>();
    @Nullable private UUID aimed;
    private int wait = -1;
    private int gap;
    // Strikes of the current turn that are still to be cast.
    private int left;
    private int raise = -1;
    private boolean rightHand;
    @Nullable private Vec3 facing;
    private int facingTicks;

    public LightningSettings settings() {
        return override != null ? override : BossConfig.get().lightning();
    }

    /** For tests: these numbers in place of the settings file's. */
    public void setSettings(@Nullable LightningSettings settings) {
        override = settings;
        wait = -1;
    }

    void tick(Boss boss) {
        LightningSettings settings = settings();
        List<ServerPlayer> targets =
                boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL);
        follow(targets);
        pending.values().removeIf(bolt -> bolt.struck() || bolt.isRemoved());
        if (raise >= 0 && raise-- == 0) {
            boss.play(rightHand ? "lightning_right" : "lightning_left", CLIP);
        }
        face(boss);
        if (settings.pauseSeconds() <= 0) {
            return;
        }
        if (wait < 0) {
            wait = ticks(settings.pauseSeconds());
        }
        if (left == 0) {
            if (wait > 0) {
                wait--;
            } else if (!targets.isEmpty()) {
                left = boss.phase() >= settings.volleyPhase() ? settings.volley() : 1;
                gap = 0;
            }
        }
        if (left == 0) {
            return;
        }
        if (targets.isEmpty()) {
            left = 0;
        } else if (gap > 0) {
            gap--;
        } else {
            strike(boss, targets, settings);
        }
    }

    private void strike(Boss boss, List<ServerPlayer> targets, LightningSettings settings) {
        ServerPlayer target = next(targets);
        if (target == null) {
            return;
        }
        boolean row = boss.phase() >= settings.volleyPhase() && settings.volley() > 1;
        Vec3 at = target.position();
        if (row) {
            Vec3 way = heading.getOrDefault(target.getUUID(), Vec3.ZERO);
            at = at.add(way.scale(ticks(settings.warningSeconds()) * settings.lead()));
        }
        aimed = target.getUUID();
        left--;
        gap = ticks(settings.gapSeconds()) - 1;
        cast(boss, target.getUUID(), at, settings);
        if (left == 0) {
            double pause = row ? settings.volleyPauseSeconds() : settings.pauseSeconds();
            wait = ticks(settings.warningSeconds()) + ticks(pause);
        }
    }

    /** One strike at a place, whoever's turn it is: for the command. */
    void cast(Boss boss, Vec3 at) {
        cast(boss, UUID.randomUUID(), at, settings());
    }

    private void cast(Boss boss, UUID waiting, Vec3 at, LightningSettings settings) {
        BoltSpec spec =
                new BoltSpec(
                        "lightning",
                        settings.width(),
                        settings.warningSeconds(),
                        settings.damage());
        Bolt bolt = Bolts.call(boss, at, spec);
        if (bolt != null) {
            pending.put(waiting, bolt);
            rightHand = !rightHand;
            raise = Math.max(0, bolt.warnTicks() - SNAP);
            facing = bolt.position();
            facingTicks = bolt.warnTicks() + LOOKS_ON;
        }
    }

    /** She looks where she strikes, so that who is meant can see it coming. */
    private void face(Boss boss) {
        if (facing == null || facingTicks-- <= 0) {
            facing = null;
            return;
        }
        Vec3 way = facing.subtract(boss.position());
        if (way.horizontalDistanceSqr() < 1) {
            return;
        }
        float goal = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        float yaw = Mth.approachDegrees(boss.getYRot(), goal, TURN);
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
    }

    /** The next after the one aimed at last, out of those no bolt is waiting for. */
    @Nullable
    private ServerPlayer next(List<ServerPlayer> targets) {
        List<ServerPlayer> free = new ArrayList<>(targets);
        free.removeIf(player -> pending.containsKey(player.getUUID()));
        free.sort(Comparator.comparing(ServerPlayer::getUUID));
        return free.stream()
                .filter(player -> aimed != null && player.getUUID().compareTo(aimed) > 0)
                .findFirst()
                .orElse(free.isEmpty() ? null : free.getFirst());
    }

    private void follow(List<ServerPlayer> targets) {
        heading.clear();
        Map<UUID, Vec3> now = new HashMap<>();
        for (ServerPlayer player : targets) {
            Vec3 at = player.position();
            Vec3 before = last.get(player.getUUID());
            if (before != null) {
                Vec3 step = at.subtract(before).multiply(1, 0, 1);
                if (step.lengthSqr() <= JUMP * JUMP) {
                    heading.put(player.getUUID(), step);
                }
            }
            now.put(player.getUUID(), at);
        }
        last.clear();
        last.putAll(now);
    }

    /** It isn't its turn: what waits to strike is gone, and it starts over. */
    void stop(Boss boss) {
        pending.values().stream().filter(bolt -> !bolt.struck()).forEach(Bolt::discard);
        pending.clear();
        last.clear();
        left = 0;
        raise = -1;
        wait = -1;
        facing = null;
        if (boss.animation().startsWith("lightning_")) {
            boss.play("", 1);
        }
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }
}
