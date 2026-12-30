package io.github.virtuouz.slop.bosses.attack;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.bosses.follower.Followers;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Any boss's attack with a weapon, whose steps and blows are moves of the combat engine. Which ones
 * is in the boss's file. Each begins at the moment in which the last one ends, and so does the next
 * attack if there is no pause. Without Slop Combat it strikes once or twice before it instead.
 */
public final class MoveAttack extends Attack<MoveSettings> {
    public static final ResourceLocation DAMAGE = SlopBosses.id("weapon");

    /** How long before a plain blow it no longer turns. */
    private static final int SETTLED = 8;

    private static final boolean ENGINE = FabricLoader.getInstance().isModLoaded("slop_combat");

    /** Whoever hangs in a hook isn't dragged where it goes down so many blocks. */
    private static final double FALLS = 2;

    /** How much farther than a stroke would like somebody may stand to be the one behind. */
    private static final double SPARE = 1.5;

    private final List<Hooked> hooked = new ArrayList<>();
    private int stroke = -1;
    @Nullable private LivingEntity aimed;
    @Nullable private Doer doer;
    private int strokeFrom;
    private int plainFrom;

    private MoveAttack(Start<MoveSettings> start) {
        super(start);
    }

    /** Before any file is read. */
    public static void register() {
        AttackKinds.register(
                new AttackKind<>(SlopBosses.id("move"), MoveSettings.CODEC, MoveAttack::new)
                        .checked(MoveSettings::problem)
                        .hurtsWith(DAMAGE));
    }

    @Override
    protected boolean begin() {
        boss.getNavigation().stop();
        if (isOrdered()) {
            // Whoever orders it wants it now, and the engine does one move at a time.
            MoveDriver.stop(boss);
        }
        return next();
    }

    static boolean reaches(
            Boss boss, MoveSettings.Stroke stroke, Vec3 from, LivingEntity target, double stands) {
        Vec3 offset = target.position().subtract(from);
        // The entry step is horizontal. It cannot carry a ground stroke up a pillar.
        if (offset.y > stroke.up() * boss.getScale() || offset.y < -1.25 * boss.getScale()) {
            return false;
        }
        MoveDriver.Entry way = stroke.way().to(from, boss.getYRot(), stands, target.position());
        if (way == null) {
            return false;
        }
        if (!ENGINE) {
            return offset.horizontalDistance() <= stroke.plain().reach();
        }
        Vec3 forward = offset.multiply(1, 0, 1).normalize();
        Vec3 step = forward.scale(way.approach());
        if (offset.y > 1.25
                && Math.abs(offset.horizontalDistance() - way.approach() - stroke.way().distance())
                        > 0.8) {
            return false;
        }
        AABB body = boss.getBoundingBox().move(from.subtract(boss.position()));
        AABB approach = body.expandTowards(step);
        AABB swing = body.move(step).expandTowards(forward.scale(stroke.advance()));
        if (offset.y > 1.25) {
            swing = swing.expandTowards(0, offset.y, 0);
        }
        return boss.level().noBlockCollision(boss, approach.minmax(swing).deflate(0.001));
    }

    private boolean next() {
        MoveSettings.Stroke now = settings.strokes().get(stroke + 1);
        LivingEntity them = aim(now);
        MoveDriver.Entry way =
                them == null
                        ? MoveDriver.Entry.NONE
                        : now.way()
                                .to(
                                        boss.position(),
                                        boss.getYRot(),
                                        attacks.stands,
                                        them.position());
        if (way == null
                || !isOrdered()
                        && them != null
                        && !boss.isNoAi()
                        && (!boss.terrain().clear(boss, boss.position(), them)
                                || !reaches(boss, now, boss.position(), them, attacks.stands))) {
            return false;
        }
        if (ENGINE) {
            Doer last = doer;
            doer = new Doer(now);
            if (!MoveDriver.start(boss, now.move(), 1, way, doer)) {
                doer = last;
                return false;
            }
            attacks.beginsMove(now.move());
        }
        stroke++;
        strokeFrom = tick;
        attacks.stands = ENGINE ? now.stands() : 0;
        aimed = them;
        if (them != null) {
            attacks.threats().meant(them);
        }
        if (now.stuckTo() > 0) {
            int own = stroke;
            at(tick + now.stuckFrom(), () -> stuck(own, true));
            at(tick + now.stuckTo(), () -> stuck(own, false));
        }
        if (!ENGINE) {
            plain(now.plain());
        }
        return true;
    }

    private void stuck(int of, boolean begins) {
        if (of == stroke && begins) {
            open();
        } else if (of == stroke) {
            close();
        }
    }

    @Nullable
    private LivingEntity aim(MoveSettings.Stroke of) {
        List<LivingEntity> there = attacks.prey(Fight.Pick.ALL);
        LivingEntity first = there.isEmpty() ? null : there.getFirst();
        return switch (of.aim()) {
            case TARGET -> attacks.focus() == null ? first : attacks.focus();
            case FARTHEST -> {
                List<LivingEntity> farthest = attacks.prey(Fight.Pick.FARTHEST);
                yield farthest.isEmpty() ? first : farthest.getFirst();
            }
            case OPPOSITE -> {
                Vec3 from = boss.position();
                double reach = of.way().distance() + of.way().forward() + SPARE;
                List<LivingEntity> others = there.stream().filter(one -> one != aimed).toList();
                List<LivingEntity> near =
                        others.stream().filter(one -> boss.distanceTo(one) <= reach).toList();
                yield (near.isEmpty() ? others : near)
                        .stream()
                                .max(
                                        Comparator.comparingDouble(one ->
                                                aimed == null
                                                        ? 0
                                                        : between(
                                                                aimed.position().subtract(from),
                                                                one.position().subtract(from))))
                                .orElse(first);
            }
            case NEGLECTED -> {
                List<LivingEntity> others = there.stream().filter(one -> one != aimed).toList();
                yield others.isEmpty() ? first : attacks.threats().longest(others);
            }
        };
    }

    /** How many degrees there are between two ways over the floor. */
    static double between(Vec3 one, Vec3 other) {
        double way = Mth.atan2(one.z, one.x) - Mth.atan2(other.z, other.x);
        return Math.abs(Mth.wrapDegrees(way * Mth.RAD_TO_DEG));
    }

    @Override
    protected void bossHurt(@Nullable String part, DamageSource source, float lost) {
        MoveSettings.Stroke now = stroke < 0 ? null : settings.strokes().get(stroke);
        if (part == null || now == null || openFor() < 0 || now.frees().isEmpty()) {
            return;
        }
        MoveSettings.Frees frees = now.frees().get();
        if (frees.part().equals(part) && !attacks.isHeldBack(frees.sort())) {
            // It counts from when the weapon is free.
            int stuck = Math.max(0, strokeFrom + now.stuckTo() - tick);
            attacks.holdBack(frees.sort(), stuck + ticks(frees.seconds()));
            sound(part(part), SoundEvents.CHAIN_BREAK, 2, 0.6F);
        }
    }

    /** Whoever hangs in it, and until when. */
    private record Hooked(LivingEntity victim, MoveSettings.Pull by, int until) {}

    private void hook(LivingEntity victim, MoveSettings.Pull by, int began) {
        hooked.removeIf(one -> one.victim == victim);
        hooked.add(new Hooked(victim, by, began + by.until()));
    }

    private void pull() {
        hooked.removeIf(one ->
                tick >= one.until
                        || !one.victim.isAlive()
                        || one.victim.level() != level
                        || one.victim.isPassenger()
                        || Downed.is(one.victim));
        for (Hooked one : List.copyOf(hooked)) {
            Vec3 place =
                    boss.position()
                            .add(
                                    new Vec3(one.by.aside(), 0, one.by.ahead())
                                            .yRot(-boss.getYRot() * Mth.DEG_TO_RAD));
            Vec3 way = place.subtract(one.victim.position()).multiply(1, 0, 1);
            double step = Math.min(one.by.speed(), way.length() / (one.until - tick));
            Vec3 now = way.normalize().scale(step);
            if (!hasFloor(one.victim, now)) {
                hooked.remove(one);
                now = Vec3.ZERO;
            }
            double fall = Math.min(0, one.victim.getDeltaMovement().y);
            // Its own steps keep it out of walls.
            one.victim.setDeltaMovement(now.x, fall, now.z);
            one.victim.hurtMarked = true;
        }
    }

    /** Nobody is dragged over an edge. */
    private boolean hasFloor(LivingEntity victim, Vec3 by) {
        AABB under = victim.getBoundingBox().move(by).expandTowards(0, -FALLS, 0);
        return !level.noCollision(victim, under);
    }

    /** A stroke is over: on to the next, or to the next attack. */
    private void strokeOver() {
        close();
        if (stroke + 1 >= settings.strokes().size() || boss.isBroughtDown() || !next()) {
            goOn();
            turnRound();
        }
    }

    /** If no other move goes on from how it stands now, it faces that way from here on. */
    private void turnRound() {
        if (attacks.stands != 0 && !MoveDriver.busy(boss)) {
            boss.setYRot(Mth.wrapDegrees(boss.getYRot() + (float) attacks.stands));
            boss.setYBodyRot(boss.getYRot());
            boss.setYHeadRot(boss.getYRot());
            attacks.stands = 0;
        }
    }

    private void threaten(double within) {
        for (LivingEntity one : everyone()) {
            if (boss.distanceToSqr(one) <= within * within) {
                attacks.threats().meant(one);
            }
        }
    }

    private boolean strike(LivingEntity victim, double factor) {
        attacks.threats().meant(victim);
        return pastOthers(
                boss, victim, () -> hurt(victim, DAMAGE, settings.damage() * factor, null));
    }

    /**
     * Vanilla ignores a weaker hit for half a second after another, and takes a stronger one only
     * in part. So a zombie's scratch would shield a player from the boss. Only the boss's own last
     * blow does that here.
     */
    public static boolean pastOthers(Boss boss, LivingEntity victim, BooleanSupplier hurt) {
        DamageSource last = victim.getLastDamageSource();
        if (last != null && last.getEntity() == boss) {
            return hurt.getAsBoolean();
        }
        int protection = victim.invulnerableTime;
        victim.invulnerableTime = 0;
        boolean done = hurt.getAsBoolean();
        if (!done && victim.invulnerableTime == 0) {
            victim.invulnerableTime = protection;
        }
        return done;
    }

    @Override
    protected void ended(Ending ending) {
        if (doer != null && ending != Ending.WHOLE) {
            doer.stopped = true;
            MoveDriver.stop(boss);
            attacks.stands = 0;
        }
    }

    /** One stroke, as the combat engine tells of it. Its last blows may come after the attack. */
    private final class Doer implements MoveDriver.Doer {
        private final MoveSettings.Stroke of;
        private final int began = tick;
        private final Map<UUID, Set<String>> struck = new HashMap<>();
        private boolean stopped;

        Doer(MoveSettings.Stroke of) {
            this.of = of;
        }

        @Override
        public boolean mayHit(Entity target) {
            return target instanceof LivingEntity one
                    && !(one instanceof Boss)
                    && !Followers.sameSide(boss, one);
        }

        @Override
        public boolean strike(MoveDriver.Strike strike) {
            if (!(strike.victim() instanceof LivingEntity victim)
                    || isSafe(victim, strike.blow())
                    || !MoveAttack.this.strike(victim, strike.damage())) {
                return false;
            }
            struck.computeIfAbsent(victim.getUUID(), any -> new HashSet<>()).add(strike.blow());
            for (MoveSettings.Pull pull : of.pulls()) {
                if (pull.blow().equals(strike.blow()) && !stopped && doer == this) {
                    hook(victim, pull, began);
                }
            }
            return true;
        }

        /** Another blow that counts as the same one has met them already. */
        private boolean isSafe(LivingEntity victim, String blow) {
            Set<String> before = struck.getOrDefault(victim.getUUID(), Set.of());
            return of.once().stream()
                    .anyMatch(group ->
                            group.contains(blow)
                                    && before.stream()
                                            .anyMatch(other ->
                                                    !other.equals(blow) && group.contains(other)));
        }

        @Override
        public boolean goesOn() {
            return !stopped && boss.isAlive() && !boss.isWeak() && !boss.isGone();
        }

        @Override
        public void strikes(String blow) {
            threaten(of.threatens());
        }

        @Override
        public void over(boolean finished) {
            if (stopped || doer != this) {
                return;
            }
            if (finished) {
                strokeOver();
            } else {
                breakOff();
            }
        }
    }

    // Without the engine

    private void plain(MoveSettings.Plain plain) {
        plainFrom = tick;
        face();
        for (int hit : plain.hits()) {
            Cue cue = cue(tick + hit).hit(() -> sweep(plain));
            if (hit == plain.hits().getFirst() && !plain.clip().isEmpty()) {
                cue.clip(new Clip(plain.clip(), plain.ticks(), hit));
            }
        }
        at(tick + plain.ticks(), this::strokeOver);
    }

    @Override
    protected void act() {
        pull();
        if (!ENGINE) {
            List<Integer> hits = settings.strokes().get(stroke).plain().hits();
            if (!hits.isEmpty() && tick - plainFrom < hits.getFirst() - SETTLED) {
                face();
            }
        }
    }

    private void face() {
        if (aimed != null && aimed.isAlive()) {
            double x = aimed.getX() - boss.getX();
            double z = aimed.getZ() - boss.getZ();
            boss.setYRot((float) Math.toDegrees(Math.atan2(z, x)) - 90);
            boss.setYBodyRot(boss.getYRot());
        }
    }

    private void sweep(MoveSettings.Plain plain) {
        AABB box = boss.getBoundingBox().inflate(plain.reach(), 1, plain.reach());
        for (LivingEntity victim : victims(box)) {
            if (plain.meets(boss.position(), boss.getYRot(), victim.position())) {
                strike(victim, 1);
            }
        }
        threaten(settings.strokes().get(stroke).threatens());
    }

    @Override
    protected boolean turns() {
        return false;
    }
}
