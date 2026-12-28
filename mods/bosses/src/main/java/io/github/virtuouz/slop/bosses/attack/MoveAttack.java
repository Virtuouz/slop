package io.github.virtuouz.slop.bosses.attack;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.bosses.follower.Followers;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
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

    private int stroke = -1;
    @Nullable private LivingEntity aimed;
    @Nullable private Doer doer;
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

    private boolean next() {
        MoveSettings.Stroke now = settings.strokes().get(stroke + 1);
        LivingEntity them = aim(now.aim());
        MoveDriver.Entry way =
                them == null
                        ? MoveDriver.Entry.NONE
                        : now.way()
                                .to(
                                        boss.position(),
                                        boss.getYRot(),
                                        attacks.stands,
                                        them.position());
        if (way == null) {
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
    private LivingEntity aim(MoveSettings.Aim aim) {
        List<LivingEntity> there = attacks.prey(Fight.Pick.ALL);
        LivingEntity first = there.isEmpty() ? null : there.getFirst();
        return switch (aim) {
            case TARGET -> attacks.focus() == null ? first : attacks.focus();
            case FARTHEST -> {
                List<LivingEntity> farthest = attacks.prey(Fight.Pick.FARTHEST);
                yield farthest.isEmpty() ? first : farthest.getFirst();
            }
            case NEGLECTED -> {
                List<LivingEntity> others = there.stream().filter(one -> one != aimed).toList();
                yield others.isEmpty() ? first : attacks.threats().longest(others);
            }
        };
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
        return hurt(victim, DAMAGE, settings.damage() * factor, null);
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
            return strike.victim() instanceof LivingEntity victim
                    && MoveAttack.this.strike(victim, strike.damage());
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
