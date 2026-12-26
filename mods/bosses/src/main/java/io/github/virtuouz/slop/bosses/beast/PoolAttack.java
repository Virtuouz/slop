package io.github.virtuouz.slop.bosses.beast;

import static io.github.virtuouz.slop.bosses.beast.BeastNumbers.count;
import static io.github.virtuouz.slop.bosses.beast.BeastNumbers.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.attack.Pass;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.beast.BeastBehavior.Exit;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * She dives into a dark pool, and the pool hunts one player, who is marked for all to see. Then it
 * lies still and shows what comes: a ring that fills, and she comes straight up; one side of it,
 * and she swipes over that; or it closes, and an upright portal opens beside her prey, with the
 * lane she will dash down. Then she dives again, after another player if there is one.
 */
final class PoolAttack extends BeastAttack<PoolAttack.Numbers> {
    /**
     * Straight up out of the pool.
     *
     * @param radius of the ring around the pool in which it hits
     * @param launch how hard it throws upward
     */
    record Uppercut(double warnSeconds, double radius, double damage, double launch) {
        static final Uppercut USUAL = new Uppercut(1.05, 2.6, 24, 0.6);

        static final Codec<Uppercut> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 0.2, 10, USUAL.warnSeconds)
                                                .forGetter(Uppercut::warnSeconds),
                                        number("radius", 0.5, 16, USUAL.radius)
                                                .forGetter(Uppercut::radius),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Uppercut::damage),
                                        number("launch", 0, 4, USUAL.launch)
                                                .forGetter(Uppercut::launch))
                                .apply(i, Uppercut::new));
    }

    /** Over one side of the pool, to the marked edge. */
    record Swipe(double warnSeconds, double reach, double degrees, double damage) {
        static final Swipe USUAL = new Swipe(1.05, 4.6, 150, 22);

        static final Codec<Swipe> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 0.35, 10, USUAL.warnSeconds)
                                                .forGetter(Swipe::warnSeconds),
                                        number("reach", 1, 16, USUAL.reach).forGetter(Swipe::reach),
                                        number("degrees", 10, 360, USUAL.degrees)
                                                .forGetter(Swipe::degrees),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Swipe::damage))
                                .apply(i, Swipe::new));
    }

    /**
     * Out of a portal.
     *
     * @param distance from the portal to her prey
     * @param length she flies so far at most, less if something is in the way
     * @param width of the lane
     */
    record Dash(double warnSeconds, double distance, double length, double width, double damage) {
        static final Dash USUAL = new Dash(1.15, 7.5, 11, 3, 25);

        static final Codec<Dash> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 0.2, 10, USUAL.warnSeconds)
                                                .forGetter(Dash::warnSeconds),
                                        number("distance", 2, 32, USUAL.distance)
                                                .forGetter(Dash::distance),
                                        number("length", 2, 32, USUAL.length)
                                                .forGetter(Dash::length),
                                        number("width", 0.5, 16, USUAL.width)
                                                .forGetter(Dash::width),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Dash::damage))
                                .apply(i, Dash::new));
    }

    /**
     * Distances are in blocks.
     *
     * @param least dives in a row, and {@code most}
     * @param huntSpeed of the pool, in blocks a second
     * @param leastHuntSeconds it hunts at least so long, however near her prey is
     * @param mostHuntSeconds and comes up near by after so long, however far
     */
    record Numbers(
            int least,
            int most,
            double huntSpeed,
            double leastHuntSeconds,
            double mostHuntSeconds,
            double radius,
            Uppercut uppercut,
            Swipe swipe,
            Dash dash) {
        static final Numbers USUAL =
                new Numbers(2, 4, 7.5, 0.9, 3.5, 1.7, Uppercut.USUAL, Swipe.USUAL, Dash.USUAL);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        count("least", 1, 10, USUAL.least)
                                                .forGetter(Numbers::least),
                                        count("most", 1, 10, USUAL.most).forGetter(Numbers::most),
                                        number("hunt_speed", 0.5, 40, USUAL.huntSpeed)
                                                .forGetter(Numbers::huntSpeed),
                                        number("least_hunt_seconds", 0, 10, USUAL.leastHuntSeconds)
                                                .forGetter(Numbers::leastHuntSeconds),
                                        number("most_hunt_seconds", 0, 20, USUAL.mostHuntSeconds)
                                                .forGetter(Numbers::mostHuntSeconds),
                                        number("radius", 0.5, 8, USUAL.radius)
                                                .forGetter(Numbers::radius),
                                        Settings.setting("uppercut", Uppercut.CODEC, USUAL.uppercut)
                                                .forGetter(Numbers::uppercut),
                                        Settings.setting("swipe", Swipe.CODEC, USUAL.swipe)
                                                .forGetter(Numbers::swipe),
                                        Settings.setting("dash", Dash.CODEC, USUAL.dash)
                                                .forGetter(Numbers::dash))
                                .apply(i, Numbers::new));

        @Nullable
        String problem() {
            if (least > most) {
                return "least is more than most";
            }
            return leastHuntSeconds > mostHuntSeconds
                    ? "least_hunt_seconds is more than most_hunt_seconds"
                    : null;
        }
    }

    // Ticks from a clip's start until she can dive again.
    private static final int UPPERCUT_FREE = 16;
    private static final int SWIPE_FREE = 17;
    private static final int DASH_FREE = 15;
    // How far before her feet her blade is while she flies.
    private static final double BLADE = 4.6;
    private static final double LANE_LOW = 0;
    private static final double LANE_HIGH = 3;
    // The blade cuts from this tick of the dash to that one.
    private static final int CUTS_FROM = 3;
    private static final int CUTS_TO = 11;
    // She swipes from so far before her prey.
    private static final double SWIPES_FROM = 2.6;
    // At the end of a hunt she comes up this near to it, if there is room.
    private static final double ROOM = 6;
    private static final int PORTALS = 12;

    private int left;
    // Where the pool is.
    private Vec3 under = Vec3.ZERO;
    // Since when the pool hunts, or 0 if it doesn't.
    private int hunts;
    private Exit exit = Exit.UPPERCUT;

    /** Where she comes out, once that is known and until the pool is there. */
    @Nullable private Vec3 goal;

    PoolAttack(Start<Numbers> start) {
        super(start);
    }

    private double poolRadius() {
        return settings.radius() * boss.getScale();
    }

    @Override
    protected boolean begin() {
        if (target() == null) {
            return false;
        }
        left = settings.least() + boss.getRandom().nextInt(settings.most() - settings.least() + 1);
        submerge();
        return true;
    }

    private void submerge() {
        left--;
        dive(poolRadius());
        at(tick + BeastClips.DIVE_TICKS, this::hunt);
    }

    private void hunt() {
        under = boss.position();
        exit = hers.nextExit(boss.getRandom());
        hunts = tick;
        hers.nextPrey(boss);
        mark(target());
        sound(under, SoundEvents.SOUL_ESCAPE.value(), 2, 0.5F);
    }

    private void mark(@Nullable LivingEntity target) {
        CompoundTag shape = poolShape(poolRadius());
        shape.putInt("prey", target == null ? -1 : target.getId());
        pool.reshape(shape);
    }

    @Override
    protected void act() {
        if (hunts == 0) {
            if (!boss.isGone()) {
                BeastBehavior.halt(boss);
            }
            return;
        }
        LivingEntity target = target();
        if (target == null) {
            // Nobody is left to hunt.
            comeUp();
            return;
        }
        if (pool.shape().getInt("prey") != target.getId()) {
            mark(target);
        }
        Vec3 to = goal != null ? goal : target.position();
        Vec3 way = to.subtract(under).multiply(1, 0, 1);
        double step = settings.huntSpeed() / 20;
        boolean there = way.length() <= step;
        Vec3 next = there ? to : under.add(way.normalize().scale(step));
        under =
                goal != null && there
                        ? goal
                        : Ground.surface(level, next.x, next.z, height(to, way));
        drift(under);
        if (tick % 6 == 0) {
            sound(under, SoundEvents.SOUL_SAND_STEP, 1.5F, 0.5F);
        }
        if (goal != null) {
            if (there) {
                strike(target);
            }
            return;
        }
        int hunted = tick - hunts;
        boolean near = way.length() <= (exit == Exit.SWIPE ? SWIPES_FROM + 1 : step + 0.5);
        if (hunted >= ticks(settings.mostHuntSeconds())
                || near && hunted >= ticks(settings.leastHuntSeconds())) {
            choose(target);
        }
    }

    /** Close to where it goes, the pool climbs to that height, as up a wall. */
    private double height(Vec3 to, Vec3 way) {
        return way.length() < 3 ? to.y : under.y;
    }

    // What comes out, and where

    /** The way out that is next, or another if there is no room for that one. */
    private void choose(LivingEntity target) {
        List<Exit> ways =
                Stream.concat(Stream.of(exit), Stream.of(Exit.values()).filter(one -> one != exit))
                        .toList();
        for (Exit way : ways) {
            if (way == Exit.DASH) {
                if (portal(target)) {
                    return;
                }
                continue;
            }
            goal = place(way, target);
            if (goal != null) {
                exit = way;
                return;
            }
        }
        comeUp();
    }

    @Nullable
    private Vec3 place(Exit way, LivingEntity target) {
        Vec3 to = target.position();
        if (under.distanceTo(to) > ROOM) {
            // It didn't catch them.
            return Ground.near(boss, under, 3, target);
        }
        if (way == Exit.SWIPE) {
            Vec3 out = under.subtract(to).multiply(1, 0, 1);
            out = out.lengthSqr() < 0.01 ? boss.getForward().multiply(-1, 0, -1) : out;
            to = to.add(out.normalize().scale(SWIPES_FROM * boss.getScale()));
        }
        return Ground.near(boss, to, 3, target);
    }

    /** There is nowhere to strike from: she rises where there is room, and that is all. */
    private void comeUp() {
        hunts = 0;
        left = 0;
        Vec3 there = Ground.near(boss, under, 8, null);
        drift(there == null ? safe : there);
        pool.stage(PoolStage.RISE);
        Vec3 up = boss.position();
        surface(up, boss.getYRot(), BeastClips.RISE);
        closePool(tick + 24);
        at(tick + BeastClips.RISE.ticks(), this::finish);
    }

    private void strike(LivingEntity target) {
        hunts = 0;
        Vec3 from = goal;
        goal = null;
        if (exit == Exit.SWIPE) {
            swipe(from, target);
        } else {
            uppercut(from, target);
        }
    }

    /** From now on the pool lies still and shows what comes. */
    private void announce(int stage, Arc arc, int warn) {
        CompoundTag shape = arc.save(poolShape(poolRadius()));
        shape.putInt("warn", warn);
        // What it covers comes first, so that the painter never sees the stage without it.
        pool.reshape(shape);
        pool.stage(stage);
        sound(arc.at(), SoundEvents.WARDEN_HEARTBEAT, 3, 0.6F);
        sound(arc.at(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.5F, 0.5F);
    }

    private void uppercut(Vec3 from, LivingEntity target) {
        Uppercut own = settings.uppercut();
        float yaw = yawTo(from, target);
        Arc ring = new Arc(from, yaw, own.radius() * boss.getScale(), 180, 0);
        int hit = tick + ticks(own.warnSeconds());
        announce(PoolStage.UPPERCUT, ring, hit - tick);
        int up = hit - BeastClips.UPPERCUT.moment();
        at(up, () -> surface(from, yaw, BeastClips.UPPERCUT));
        at(up + 1, () -> boss.movePart("scythe_right", new Vec3(1, 3, 1.6), 2));
        at(up + 12, () -> boss.resetPart("scythe_right", 0.4));
        own(() -> boss.resetPart("scythe_right", 0.4));
        Pass once = new Pass();
        for (int i = 0; i < BLOW; i++) {
            at(hit + i, () -> rise(ring, once));
        }
        at(hit, () -> sound(from, SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.4F));
        closePool(up + 14);
        after(up + UPPERCUT_FREE, up + BeastClips.UPPERCUT.ticks());
    }

    private void rise(Arc ring, Pass once) {
        // Her blade goes higher than she stands.
        cut(ring, 1, -0.5, 5.5, once, BeastAttacks.RISING, settings.uppercut().damage());
    }

    @Override
    void struck(LivingEntity one) {
        if (exit == Exit.UPPERCUT && settings.uppercut().launch() > 0) {
            one.push(0, settings.uppercut().launch(), 0);
            one.hurtMarked = true;
        }
    }

    private void swipe(Vec3 from, LivingEntity target) {
        Swipe own = settings.swipe();
        float yaw = yawTo(from, target);
        Arc arc = new Arc(from, yaw, own.reach() * boss.getScale(), own.degrees() / 2, 1);
        int hit = tick + ticks(own.warnSeconds());
        announce(PoolStage.SWIPE, arc, hit - tick);
        int up = hit - BeastClips.POOL_SWIPE.moment();
        at(up, () -> surface(from, yaw, BeastClips.POOL_SWIPE));
        swing(hit, true);
        blow(arc, hit, 0, own.damage());
        closePool(up + 18);
        after(up + SWIPE_FREE, up + BeastClips.POOL_SWIPE.ticks());
    }

    private static float yawTo(Vec3 from, LivingEntity target) {
        Vec3 way = target.position().subtract(from);
        return way.horizontalDistanceSqr() < 0.04 ? target.getYRot() + 180 : BeastBehavior.yaw(way);
    }

    /** The next dive, or the end once the clip is over. */
    private void after(int free, int end) {
        if (left > 0) {
            at(free, this::submerge);
        } else {
            at(end, this::finish);
        }
    }

    // The portal

    /** Opens one beside her prey, where there is a lane for her. */
    private boolean portal(LivingEntity target) {
        Dash own = settings.dash();
        double scale = boss.getScale();
        double first = boss.getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < PORTALS; i++) {
            double angle = first + Math.PI * 2 * i / PORTALS;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 from =
                    Ground.stand(
                            boss, target.position().add(out.scale(own.distance() * scale)), target);
            if (from == null) {
                continue;
            }
            Vec3 way = out.scale(-1);
            double gets = Ground.way(boss, from, way, own.length() * scale);
            // She has to get to them, or her blade does.
            if (gets >= (own.distance() - 1.5) * scale) {
                exit = Exit.DASH;
                dash(from, way, gets);
                return true;
            }
        }
        return false;
    }

    private void dash(Vec3 from, Vec3 way, double gets) {
        hunts = 0;
        Dash own = settings.dash();
        closePool(tick);
        float yaw = BeastBehavior.yaw(way);
        boss.setPos(from);
        Track flight = Ground.lane(level, from, way, gets);
        double reach = gets + blade(flight.end(), way);
        Track lane = Ground.lane(level, from, way, reach);
        int warn = ticks(own.warnSeconds());
        int hit = tick + warn;
        int out = hit - BeastClips.DASH.moment();
        CompoundTag shape = new CompoundTag();
        shape.putFloat("yaw", yaw);
        shape.putDouble("length", reach);
        shape.putDouble("height", boss.getBbHeight());
        shape.putDouble("width", own.width() * boss.getScale());
        shape.putInt("warn", out - tick);
        shape.putInt("flight", BeastClips.DASH_TICKS);
        show(BeastAttacks.PORTAL, from, out - tick + BeastClips.DASH_TICKS + 18, shape);
        sound(from, SoundEvents.RESPAWN_ANCHOR_CHARGE, 3, 0.5F);
        sound(from, SoundEvents.WARDEN_HEARTBEAT, 3, 0.6F);
        at(
                out,
                () -> {
                    surface(from, yaw, BeastClips.DASH);
                    boss.movePart("scythe_right", new Vec3(0.4, 0.6, 3.6), 3);
                    own(() -> boss.resetPart("scythe_right", 0.4));
                    sound(from, SoundEvents.TRIDENT_RIPTIDE_2.value(), 2.5F, 0.6F);
                });
        lean(out + 1, out + 14);
        Pass once = new Pass();
        for (int i = 1; i <= BeastClips.DASH_TICKS; i++) {
            int now = i;
            at(out + i, () -> fly(flight, lane, now, once));
        }
        at(out + 14, () -> boss.resetPart("scythe_right", 0.4));
        after(out + DASH_FREE, out + BeastClips.DASH.ticks());
    }

    /** How far her blade gets beyond the end of her flight, before a wall. */
    private double blade(Vec3 end, Vec3 way) {
        double most = BLADE * boss.getScale();
        Vec3 chest = end.add(0, 1.2, 0);
        for (double s = 0.5; s <= most; s += 0.5) {
            if (!Ground.open(level, chest, chest.add(way.scale(s)))) {
                return s - 0.5;
            }
        }
        return most;
    }

    /** How far she has got, quick at once and slower at the end. */
    static double flown(int tick, double length) {
        double share = Mth.clamp((double) tick / BeastClips.DASH_TICKS, 0, 1);
        return length * (1 - (1 - share) * (1 - share) * 0.5 - (1 - share) * 0.5);
    }

    private void fly(Track flight, Track lane, int now, Pass once) {
        double before = flown(now - 1, flight.length());
        double here = flown(now, flight.length());
        boss.setDeltaMovement(Vec3.ZERO);
        boss.resetFallDistance();
        boss.setPos(flight.at(here));
        safe = boss.position();
        if (now < CUTS_FROM || now > CUTS_TO) {
            return;
        }
        double tip = Math.min(lane.length(), here + BLADE * boss.getScale());
        double half = settings.dash().width() * boss.getScale() / 2;
        AABB near = new AABB(lane.at(before), lane.at(tip)).inflate(half + 1, 4, half + 1);
        for (LivingEntity one : victims(near)) {
            // As at a swipe, the line on the ground is the edge.
            double line = half - one.getBbWidth() / 2;
            if (lane.touches(one.getBoundingBox(), before, tip, line, LANE_LOW, LANE_HIGH)
                    && once.hits(one, tick)) {
                hurt(one, BeastAttacks.DASH, settings.dash().damage(), null);
            }
        }
    }
}
