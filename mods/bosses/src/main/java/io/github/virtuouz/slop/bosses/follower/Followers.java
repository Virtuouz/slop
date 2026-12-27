package io.github.virtuouz.slop.bosses.follower;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.called.CalledMob;
import io.github.virtuouz.slop.bosses.called.Calls;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The followers of one boss, on the server. It keeps what there is to know of each, puts them into
 * the world, and takes them out again. A fight asks it to {@link #revive} and to {@link #hold}
 * them; they ask it for their turn.
 *
 * <p>Only what is kept here is saved, as part of the boss. So there is never one too many or too
 * few, in whatever order chunks load.
 */
public final class Followers {
    // One farther from its boss than this when it comes back is put beside it.
    private static final double FAR = 48;
    private static final int COUNT_TICKS = 10;
    private static final int ASKING_TICKS = 20;
    private static final int STREAM_TICKS = 4;
    // In degrees a tick, faster than any boss with fixed ones turns.
    private static final float BEARING_STEP = 8;
    // Farther than this in a tick isn't a movement.
    private static final double JUMP = 2;

    private final Boss boss;
    private Calls called;
    private final List<Slot> slots = new ArrayList<>();
    private boolean mustered;
    // Further players in the fight. It only grows during one.
    private int extra;
    // Whose turn it is, and how long still.
    private final Map<Slot, Integer> turns = new LinkedHashMap<>();
    private int turnPause;
    private int held;
    private int staying;
    private final List<Slot> revived = new ArrayList<>();
    private int reviveLeft;
    private float reviveTaken;
    private int revivePause;
    private long tickedAt = Long.MIN_VALUE / 2;
    @Nullable private FollowerConfig testConfig;
    // Which way the places of fixed ones are turned, and how deep they have sunk with the boss: 1
    // is out of sight.
    private float bearing = Float.NaN;
    private float sunk;
    private float sinking;
    private float surfacing = 0.05F;

    public Followers(Boss boss) {
        this.boss = boss;
        called = new Calls(boss);
    }

    public Boss boss() {
        return boss;
    }

    /** What it has called into the fight, which has no place beside it and isn't revived. */
    public Calls called() {
        return called;
    }

    /**
     * Its life ends, but not its fight: what it called goes, except for what stays in its next
     * life. That waits for {@link #takeOver} by the next body.
     */
    public Calls handOver() {
        Calls stays = called;
        stays.nextLife();
        stays.await();
        called = new Calls(boss);
        return stays;
    }

    public void takeOver(Calls stayed) {
        stayed.belongTo(boss);
        called = stayed;
    }

    /** Whether this is the boss itself, one of its followers or something it called. */
    public static boolean sameSide(Boss boss, @Nullable Entity entity) {
        return entity == boss
                || entity instanceof Follower follower && follower.boss() == boss
                || entity instanceof CalledMob called && called.boss() == boss;
    }

    private FollowerConfig config() {
        return testConfig != null ? testConfig : BossConfig.get().followers();
    }

    /**
     * Other numbers than the config's, for this one boss. For tests; how many there are is only
     * asked before its first tick.
     */
    public void setConfig(@Nullable FollowerConfig config) {
        testConfig = config;
    }

    private TroopSettings settings() {
        return config().troop(boss.kind().name());
    }

    private FollowerSettings settings(FollowerKind kind) {
        return kind.numbers().apply(config());
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    // What there is

    /** Those in the world now, also the remains. */
    public List<Follower> all() {
        return slots.stream()
                .map(slot -> slot.entity)
                .filter(entity -> entity != null && !entity.isRemoved())
                .toList();
    }

    /** How many it has, wherever they are. */
    public int count() {
        return slots.size();
    }

    public int up() {
        return (int) slots.stream().filter(slot -> slot.state == Slot.State.UP).count();
    }

    /** A line about each, for operators. */
    public List<String> describe() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            String state =
                    switch (slot.state) {
                        case UP -> "up, " + Math.round(slot.health) + " health";
                        case DOWN -> "down";
                        case AWAY -> "away for " + (returnTicks(slot) - slot.since) / 20 + " s";
                    };
            lines.add((i + 1) + ": " + slot.kind.name() + ", " + state);
        }
        return lines;
    }

    // Each tick

    /** Called by the boss, also while it dies. */
    public void tick() {
        Parts.FOLLOWERS.enter();
        try {
            tickUnmeasured();
        } finally {
            Parts.FOLLOWERS.exit();
        }
    }

    private void tickUnmeasured() {
        if (boss.level().isClientSide || boss.isRemoved()) {
            return;
        }
        tickedAt = boss.level().getGameTime();
        muster();
        if (boss.isAlive()) {
            if (boss.tickCount % COUNT_TICKS == 0) {
                countPlayers();
            }
            stepTurns();
            stepRevive();
            if (staying > 0) {
                staying--;
            }
        }
        steer();
        slots.forEach(this::step);
        called.tick();
    }

    /** Whether they may do anything: the boss goes on, and has arrived. */
    boolean acting() {
        return boss.isAlive()
                && !boss.isRemoved()
                && !boss.isArriving()
                && boss.level().getGameTime() - tickedAt <= 1;
    }

    private void muster() {
        if (mustered) {
            return;
        }
        mustered = true;
        if (!boss.life().followers()) {
            return;
        }
        for (FollowerKind kind : FollowerKinds.of(boss.kind().name())) {
            if (kind.firstLifeOnly() && boss.lifeNumber() > 0) {
                continue;
            }
            for (int number = 0; number < settings(kind).count(); number++) {
                Slot slot = new Slot(kind, number);
                slot.health = maxHealth(kind);
                slot.at = beside(slot);
                slot.yaw = boss.getYRot();
                slots.add(slot);
            }
        }
    }

    // Those that are fixed to their boss

    /**
     * The places turn as the boss does. While it raises one they wait for it instead, so that it
     * can turn to whom it raises.
     */
    private void steer() {
        if (Float.isNaN(bearing)) {
            bearing = boss.getYRot();
        } else if (!isReviving() && boss.isAlive()) {
            // Its body, which is what players see turning.
            bearing = Mth.approachDegrees(bearing, boss.yBodyRot, BEARING_STEP);
        }
        if (boss.isGone()) {
            sunk = 1;
        } else if (sinking > 0) {
            sunk = Math.min(1, sunk + sinking);
        } else {
            sunk = Math.max(0, sunk - surfacing);
        }
        sinking = 0;
    }

    /**
     * Fixed ones sink into the ground with the boss, to be called in each tick in which it sinks.
     * While it is gone they are too, and then they come up around it.
     *
     * @param down the ticks it takes to sink
     * @param up and to come up again
     */
    public void sink(int down, int up) {
        sinking = 1F / Math.max(1, down);
        surfacing = 1F / Math.max(1, up);
        hold(2);
    }

    private boolean sunken(Slot slot) {
        return slot.kind.fixed() && sunk > 0;
    }

    private void place(Slot slot, Follower follower) {
        Vec3 to = fixedPlace(slot);
        follower.setInvisible(boss.isGone());
        if (follower.position().distanceTo(to) > JUMP) {
            follower.teleportTo(to.x, to.y, to.z);
        } else {
            follower.setPos(to);
        }
        follower.setDeltaMovement(Vec3.ZERO);
        follower.resetFallDistance();
        if (follower.getTarget() == null) {
            follower.setYRot(bearing);
            follower.setYHeadRot(bearing);
        }
    }

    /**
     * On the ground at its place beside the boss. In front of a wall it comes nearer to the boss,
     * and where the ground falls away it stays at the boss's height.
     */
    private Vec3 fixedPlace(Slot slot) {
        Vec3 last = boss.position();
        for (double share = 1; share > 0.2; share -= 0.2) {
            Vec3 spot = spot(slot, bearing, share);
            double ground = Terrain.height(boss.level(), spot.x, spot.z, spot.y, 2, 3);
            last =
                    new Vec3(
                            spot.x,
                            Double.isNaN(ground) || Math.abs(ground - spot.y) > 2 ? spot.y : ground,
                            spot.z);
            if (fits(slot, last)) {
                break;
            }
        }
        double deep = slot.kind.height() * boss.getScale() * 1.3;
        return last.subtract(0, deep * sunk, 0);
    }

    // All

    private void step(Slot slot) {
        if (boss.isAlive()) {
            if (slot.rising > 0) {
                slot.rising--;
            }
            if (slot.state != Slot.State.UP) {
                slot.since++;
                if (slot.state == Slot.State.AWAY && slot.since >= returnTicks(slot)) {
                    raise(slot, 1);
                }
            }
        }
        if (slot.entity != null && slot.entity.isRemoved()) {
            slot.entity = null;
        }
        // One that is gone shows how it goes first.
        boolean shown = slot.state != Slot.State.AWAY || slot.since < slot.kind.fallTicks();
        if (!shown) {
            remove(slot);
        } else if (slot.entity == null) {
            appear(slot);
        } else {
            keep(slot, slot.entity);
        }
    }

    private void appear(Slot slot) {
        if (slot.kind.fixed()) {
            slot.at = fixedPlace(slot);
        } else if (slot.at.distanceTo(boss.position()) > FAR) {
            slot.at = beside(slot);
        }
        ServerLevel level = (ServerLevel) boss.level();
        // One put where no chunk is would be lost.
        if (!level.isLoaded(BlockPos.containing(slot.at))) {
            return;
        }
        Follower follower = FollowerKinds.type(slot.kind.name()).create(level);
        follower.belongTo(this, slot);
        follower.moveTo(slot.at.x, slot.at.y, slot.at.z, slot.yaw, 0);
        follower.setYBodyRot(slot.yaw);
        follower.setYHeadRot(slot.yaw);
        follower.getAttribute(Attributes.SCALE).setBaseValue(boss.getScale());
        follower.refreshDimensions();
        follower.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(slot.kind.speed());
        follower.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth(slot.kind));
        follower.setHealth(slot.state == Slot.State.UP ? slot.health : 1);
        follower.setLook(slot.look);
        if (!slot.name.isEmpty()) {
            follower.setCustomName(
                    Component.Serializer.fromJson(slot.name, level.registryAccess()));
        }
        follower.setDown(slot.state != Slot.State.UP);
        follower.setShielded(isShielded(slot));
        follower.setInvisible(slot.kind.fixed() && boss.isGone());
        follower.setNoAi(boss.isNoAi());
        slot.entity = follower;
        slot.stuck = 0;
        slot.nearest = Double.MAX_VALUE;
        level.addFreshEntity(follower);
        if (boss.isArriving() && slot.state == Slot.State.UP) {
            follower.play("spawn", ticks(boss.settings().arrivalSeconds()));
        } else if (slot.rising > 0) {
            follower.play(risingAnimation(slot), slot.rising);
        }
    }

    private boolean isShielded(Slot slot) {
        return slot.state == Slot.State.UP
                && (boss.isArriving() || slot.rising > 0 || sunken(slot));
    }

    /** What has to be done for one that is in the world. */
    private void keep(Slot slot, Follower follower) {
        follower.setShielded(isShielded(slot));
        follower.setNoAi(boss.isNoAi());
        // It dies with its boss, and then stays where it fell.
        if (!boss.isAlive()) {
            note(slot);
            return;
        }
        if (slot.kind.fixed()) {
            place(slot, follower);
            note(slot);
            return;
        }
        boolean lost = follower.isInLava() && !boss.isInLava();
        if (lost) {
            putBeside(slot, follower);
        } else if (slot.state == Slot.State.UP && !boss.isArriving()) {
            follow(slot, follower);
        }
        note(slot);
    }

    private void follow(Slot slot, Follower follower) {
        double across = follower.position().subtract(boss.position()).horizontalDistance();
        boolean near =
                across <= slot.kind.near() * boss.getScale() + 2
                        && Math.abs(follower.getY() - boss.getY()) <= slot.kind.near();
        if (near || staying > 0 || across < slot.nearest - 1) {
            slot.nearest = across;
            slot.stuck = 0;
        } else if (++slot.stuck > ticks(settings().stuckSeconds())) {
            putBeside(slot, follower);
        }
    }

    void putBeside(Slot slot, Follower follower) {
        Vec3 to = beside(slot);
        follower.getNavigation().stop();
        follower.teleportTo(to.x, to.y, to.z);
        follower.setDeltaMovement(Vec3.ZERO);
        follower.resetFallDistance();
        follower.clearFire();
        slot.at = to;
        slot.stuck = 0;
        slot.nearest = Double.MAX_VALUE;
    }

    /** Its place next to the boss, or where the boss is if that place is no good. */
    private Vec3 beside(Slot slot) {
        Vec3 spot = spot(slot, boss.getYRot(), 1);
        return fits(slot, spot) ? spot : boss.position();
    }

    private Vec3 spot(Slot slot, float yaw, double share) {
        Vec3 place = slot.kind.places().get(slot.number % slot.kind.places().size());
        // More than there are places stand farther out.
        double out = share * boss.getScale() * (1 + slot.number / slot.kind.places().size());
        Vec3 front = Vec3.directionFromRotation(0, yaw);
        return boss.position()
                .add(front.scale(place.z * out))
                .add(-front.z * place.x * out, place.y, front.x * place.x * out);
    }

    private boolean fits(Slot slot, Vec3 spot) {
        return boss.level().isLoaded(BlockPos.containing(spot))
                && boss.level()
                        .noCollision(
                                FollowerKinds.type(slot.kind.name())
                                        .getDimensions()
                                        .scale(boss.getScale())
                                        .makeBoundingBox(spot));
    }

    /** Takes over what the creature in the world knows best. */
    private void note(Slot slot) {
        Follower follower = slot.entity;
        if (follower == null || follower.isRemoved()) {
            return;
        }
        slot.at = follower.position();
        slot.yaw = follower.getYRot();
        slot.look = follower.look();
        slot.name =
                follower.hasCustomName()
                        ? Component.Serializer.toJson(
                                follower.getCustomName(), boss.level().registryAccess())
                        : "";
        if (slot.state == Slot.State.UP) {
            slot.health = follower.getHealth();
        }
    }

    private static void remove(Slot slot) {
        if (slot.entity != null) {
            slot.entity.discard();
            slot.entity = null;
        }
    }

    // Health

    private float maxHealth(FollowerKind kind) {
        FollowerSettings settings = settings(kind);
        return (float) (settings.health() * (1 + settings.healthPerPlayer() / 100 * extra));
    }

    private void countPlayers() {
        if (!boss.fight().engaged()) {
            return;
        }
        int players = boss.fight().present(boss, boss.settings().calmRange()).size();
        int now = Math.clamp(players - 1, 0, boss.rules().maxExtraPlayers());
        if (now <= extra) {
            return;
        }
        Map<Slot, Float> shares = new LinkedHashMap<>();
        slots.forEach(slot -> shares.put(slot, slot.health / maxHealth(slot.kind)));
        extra = now;
        shares.forEach((slot, share) -> {
            slot.health = share * maxHealth(slot.kind);
            if (slot.entity != null && slot.state == Slot.State.UP) {
                slot.entity.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth(slot.kind));
                slot.entity.setHealth(slot.health);
            }
        });
    }

    // Defeat and coming back

    private int returnTicks(Slot slot) {
        return Math.max(slot.kind.fallTicks(), ticks(settings(slot.kind).returnSeconds()));
    }

    void defeated(Slot slot) {
        if (slot.state != Slot.State.UP) {
            return;
        }
        note(slot);
        slot.state =
                slot.kind.defeat() == FollowerKind.Defeat.DEAD ? Slot.State.DOWN : Slot.State.AWAY;
        slot.since = 0;
        slot.rising = 0;
        slot.health = 0;
        turns.remove(slot);
        if (slot.entity != null) {
            slot.entity.setDown(true);
        }
    }

    private void raise(Slot slot, double share) {
        // Gone ones come back beside the boss, the dead where they lie.
        slot.revived = slot.state == Slot.State.DOWN;
        if (slot.state == Slot.State.AWAY) {
            slot.at = beside(slot);
            remove(slot);
        }
        slot.state = Slot.State.UP;
        slot.since = 0;
        slot.rising = slot.kind.riseTicks();
        slot.health = (float) (maxHealth(slot.kind) * share);
        slot.stuck = 0;
        slot.nearest = Double.MAX_VALUE;
        Follower follower = slot.entity;
        if (follower != null) {
            follower.setDown(false);
            follower.setShielded(true);
            follower.setHealth(slot.health);
            follower.play(risingAnimation(slot), slot.rising);
        }
    }

    /** A model without {@code revive} plays {@code spawn} instead. */
    private static String risingAnimation(Slot slot) {
        return slot.revived ? "revive" : "spawn";
    }

    /** Defeats the one with this number in {@link #describe}, from 1. */
    public boolean defeat(int number) {
        if (number < 1 || number > slots.size() || slots.get(number - 1).state != Slot.State.UP) {
            return false;
        }
        defeated(slots.get(number - 1));
        return true;
    }

    /** Raises the one with this number in {@link #describe} at once, from 1. */
    public boolean reviveNow(int number) {
        if (number < 1 || number > slots.size() || slots.get(number - 1).state == Slot.State.UP) {
            return false;
        }
        Slot slot = slots.get(number - 1);
        raise(slot, settings(slot.kind).reviveHealth());
        return true;
    }

    // Reviving, by the boss

    /**
     * Starts to revive the one that has been dead the longest. False if none is, or the boss can't
     * now.
     */
    public boolean revive() {
        return startReviving(dead().stream().limit(1).toList());
    }

    /** The same for all the dead at once. */
    public boolean reviveAll() {
        return startReviving(dead());
    }

    /** Who is being revived now. */
    public List<Follower> reviving() {
        return revived.stream()
                .map(slot -> slot.entity)
                .filter(entity -> entity != null && !entity.isRemoved())
                .toList();
    }

    public boolean isReviving() {
        return !revived.isEmpty();
    }

    /** The ticks until those being revived are up. */
    public int reviveLeft() {
        return reviveLeft;
    }

    /** Whether one lies dead that could be revived. */
    public boolean anyDead() {
        return slots.stream().anyMatch(slot -> slot.state == Slot.State.DOWN);
    }

    private List<Slot> dead() {
        return slots.stream()
                .filter(slot -> slot.state == Slot.State.DOWN)
                .sorted(Comparator.comparingInt((Slot slot) -> slot.since).reversed())
                .toList();
    }

    /** Whether {@link #revive} would start now. */
    public boolean canRevive() {
        return anyDead()
                && !isReviving()
                && revivePause <= 0
                && boss.isAlive()
                && !boss.isArriving()
                && !boss.isWeak()
                && !boss.isGone();
    }

    /** Breaks it off, if it is going on. */
    public void stopReviving() {
        if (isReviving()) {
            endReviving(false);
        }
    }

    private boolean startReviving(List<Slot> who) {
        if (!canRevive()) {
            return false;
        }
        revived.addAll(who);
        reviveLeft = ticks(settings().reviveSeconds());
        reviveTaken = 0;
        return true;
    }

    private void stepRevive() {
        if (revivePause > 0) {
            revivePause--;
        }
        if (!isReviving()) {
            return;
        }
        // Raised by other means meanwhile.
        revived.removeIf(slot -> slot.state != Slot.State.DOWN);
        if (revived.isEmpty() || boss.isWeak() || boss.isGone()) {
            endReviving(false);
        } else if (--reviveLeft <= 0) {
            revived.forEach(slot -> raise(slot, settings(slot.kind).reviveHealth()));
            endReviving(true);
        } else if (reviveLeft % STREAM_TICKS == 0) {
            revived.forEach(this::stream);
        }
    }

    /** A thread from the boss to the remains, so that players see whom it is for. */
    private void stream(Slot slot) {
        Vec3 from = boss.getEyePosition();
        Vec3 to = slot.at.add(0, 0.3, 0);
        int steps = (int) Math.ceil(from.distanceTo(to) * 2);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, (double) i / Math.max(1, steps));
            ((ServerLevel) boss.level())
                    .sendParticles(boss.behavior().reviveThread(), at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    private void endReviving(boolean done) {
        revived.clear();
        reviveLeft = 0;
        revivePause = ticks(settings().revivePauseSeconds());
        boss.behavior().reviveEnded(boss, done);
        if (boss.attacks() != null) {
            boss.attacks().reviveEnded(done);
        }
    }

    /** The boss lost this much health. */
    public void bossHurt(float lost) {
        if (!isReviving()) {
            return;
        }
        reviveTaken += lost;
        if (reviveTaken >= settings().reviveBreakShare() * boss.getMaxHealth()) {
            endReviving(false);
        }
    }

    // Turns

    /**
     * Whether it may attack now, for this long. Only so many do at once, with a pause between, and
     * the one who has waited longest goes first.
     */
    public boolean takeTurn(Follower follower, int ticks) {
        Slot slot = follower.slot();
        if (slot == null || slot.state != Slot.State.UP) {
            return false;
        }
        long now = boss.level().getGameTime();
        slot.asked = now;
        if (held > 0
                || turnPause > 0
                || turns.containsKey(slot)
                || turns.size() >= settings().attackers()) {
            return false;
        }
        boolean another =
                slots.stream()
                        .anyMatch(other ->
                                other != slot
                                        && other.state == Slot.State.UP
                                        && !turns.containsKey(other)
                                        && now - other.asked <= ASKING_TICKS
                                        && other.lastTurn < slot.lastTurn);
        if (another) {
            return false;
        }
        slot.lastTurn = now;
        turns.put(slot, Math.max(1, ticks));
        return true;
    }

    public boolean hasTurn(Follower follower) {
        return turns.containsKey(follower.slot());
    }

    /**
     * Nobody attacks for this long, as during a great attack of the boss. Turns that are running
     * end at once.
     */
    public void hold(int ticks) {
        held = Math.max(held, ticks);
        turns.clear();
    }

    public boolean isHeld() {
        return held > 0;
    }

    private void stepTurns() {
        if (held > 0) {
            held--;
        }
        if (turnPause > 0) {
            turnPause--;
        }
        var each = turns.entrySet().iterator();
        while (each.hasNext()) {
            var turn = each.next();
            turn.setValue(turn.getValue() - 1);
            if (turn.getValue() <= 0) {
                each.remove();
                turnPause = ticks(settings().attackPauseSeconds());
            }
        }
    }

    // What happens to the boss

    /** The boss was elsewhere at once: they are slow to follow, and stay behind for a while. */
    public void bossJumped() {
        staying = ticks(settings().stayBehindSeconds());
    }

    boolean staying() {
        return staying > 0;
    }

    /** It was defeated: they fall where they are and don't get up again. */
    public void bossDied() {
        called.end();
        stopReviving();
        turns.clear();
        for (Slot slot : slots) {
            if (slot.state == Slot.State.UP) {
                note(slot);
                slot.state = Slot.State.DOWN;
                slot.since = 0;
                slot.rising = 0;
                slot.health = 0;
                if (slot.entity != null) {
                    slot.entity.setDown(true);
                }
            }
        }
    }

    /** The fight is over: all come back, whole. */
    public void reset() {
        dismiss();
        slots.clear();
        mustered = false;
        extra = 0;
        bearing = Float.NaN;
        sunk = 0;
        turns.clear();
        turnPause = 0;
        held = 0;
        staying = 0;
        revived.clear();
        reviveLeft = 0;
        revivePause = 0;
    }

    /** Forgets them all, and asks anew how many there are. */
    public void dissolve() {
        dismiss();
        slots.clear();
        mustered = false;
    }

    /** Takes them out of the world. What is known of them stays. */
    public void dismiss() {
        called.dismiss();
        slots.forEach(slot -> {
            note(slot);
            remove(slot);
        });
    }

    // Saving

    public void save(CompoundTag own) {
        if (!mustered) {
            return;
        }
        slots.forEach(this::note);
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        slots.forEach(slot -> list.add(slot.save()));
        tag.put("slots", list);
        tag.putInt("extra", extra);
        tag.putFloat("sunk", sunk);
        if (!Float.isNaN(bearing)) {
            tag.putFloat("bearing", bearing);
        }
        tag.putInt("turn_pause", turnPause);
        tag.putInt("held", held);
        tag.putInt("staying", staying);
        tag.putInt("revive", reviveLeft);
        tag.putFloat("revive_taken", reviveTaken);
        tag.putInt("revive_pause", revivePause);
        tag.putIntArray("revived", revived.stream().mapToInt(slots::indexOf).toArray());
        own.put("followers", tag);
    }

    public void load(CompoundTag own) {
        reset();
        if (!own.contains("followers")) {
            return;
        }
        CompoundTag tag = own.getCompound("followers");
        mustered = true;
        // First, as full health depends on it.
        extra = tag.getInt("extra");
        sunk = tag.getFloat("sunk");
        bearing = tag.contains("bearing") ? tag.getFloat("bearing") : Float.NaN;
        for (Tag each : tag.getList("slots", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            // A kind that is no more is left out.
            FollowerKinds.of(boss.kind().name()).stream()
                    .filter(kind -> kind.name().equals(entry.getString("kind")))
                    .forEach(kind -> {
                        Slot slot = new Slot(kind, entry.getInt("number"));
                        if (!slot.load(entry)) {
                            SlopBosses.LOGGER.warn(
                                    "A follower {} of {} had the unknown state {}: it is up again",
                                    kind.name(),
                                    boss.kind().name(),
                                    entry.getString("state"));
                            slot.health = maxHealth(kind);
                            slot.since = 0;
                            slot.rising = 0;
                        }
                        slots.add(slot);
                    });
        }
        turnPause = tag.getInt("turn_pause");
        held = tag.getInt("held");
        staying = tag.getInt("staying");
        reviveLeft = tag.getInt("revive");
        reviveTaken = tag.getFloat("revive_taken");
        revivePause = tag.getInt("revive_pause");
        for (int index : tag.getIntArray("revived")) {
            if (index >= 0 && index < slots.size()) {
                revived.add(slots.get(index));
            }
        }
    }
}
