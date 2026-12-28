package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A titled miniboss's weak state, in which it can be hurt reliably.
 *
 * <p>To give a boss one, extend this class in its moves file and return a new one from {@link
 * MoveSet#newExposure}. Each state gets its own object, so unlike a {@link Move} it may keep what
 * it needs in fields. Only what must last longer than one state goes on the mob.
 *
 * <p>{@link MoveSet} does the rest: it counts the special moves, starts the state, keeps special
 * moves out of it, shows the start and end signals, turns the boss bar white and ends it. A
 * subclass has to choose its {@link #control}, and may override the other choices and hooks.
 *
 * <ul>
 *   <li><b>Stages</b> are up to the subclass: watch the age in {@link #tick}, switch the looping
 *       animation with {@link #loop} and show one-off ones with {@link #play}. {@link #extend} and
 *       {@link #setRemaining} change when it ends, and {@link #breakOpen} ends it early.
 *   <li><b>Undoing:</b> {@link #end} is always called, also on death and unloading, so undo there
 *       whatever was changed on the mob. Where it does more, ask {@link #isLeaving} first. Change
 *       attributes only with transient modifiers, which are gone after a restart anyway. Add
 *       entities with {@link #place} and cobwebs with {@link TemporaryWebs}, which also go away
 *       after a crash. {@link Steering} lets go of other mobs by itself.
 *   <li><b>Animations:</b> a loop only needs to be in the animation file. A one-off also needs its
 *       strike time in the client's {@code BossModels}, as moves do.
 * </ul>
 */
abstract class Exposure {
    /** How much of itself the boss is in charge of. */
    enum Control {
        /** It stands where it is, and can't be knocked back. The state may still move it. */
        HELD,
        /**
         * It can walk, but only where the state sends it: its goals choose nothing. On switching to
         * this in the middle of a state, stop its navigation or give it a new path, or it goes on
         * along the old one.
         */
        STEERED,
        /** Its normal AI runs, so it walks, flees and picks targets as usual. */
        FREE
    }

    enum Ending {
        /** Its time was up. */
        RAN_OUT,
        /** {@link #breakOpen} ended it. */
        BROKEN,
        /**
         * The boss died or unloaded. Only undo things: no attacks, sounds or other new effects for
         * an unloaded one.
         */
        CUT_SHORT
    }

    /** The signal that teaches players to strike, the same for every boss. */
    private static final Fx.Theme GOLD = new Fx.Theme(0xFFE9A8, 0xA8894A);

    private static final int WARNING_TICKS = 10;

    protected Mob mob;
    protected Values values;
    private MoveSet moves;
    private double growth = 1;
    private int age;
    private int endsAt;
    private boolean warned;
    private boolean broken;
    private boolean leaving;
    private float health;
    private float taken;
    private int posed;
    private int posedUntil;

    /** For {@link MoveSet}: the last game tick it ran in. */
    long lastTick;

    abstract Control control();

    /** How long it lasts in ticks, unless it is changed while it runs. */
    int length() {
        return values.ticks("vulnerable_seconds");
    }

    /** Special moves are never used. Basic attacks are only if this is true. */
    boolean mayUseBasics() {
        return false;
    }

    /** Above 1, basic attacks started during it wind up, recover and return that much faster. */
    double basicSpeed() {
        return 1;
    }

    /** What to multiply this damage by. Asked for every hit, so it may change at any time. */
    double damageMultiplier(DamageSource source) {
        return values.get("vulnerable_damage_multiplier");
    }

    /** True to keep the boss's own protection, such as a shield or a ward, during the state. */
    boolean keepsProtection() {
        return false;
    }

    /**
     * False for a state that chooses whom to go for itself: damage then doesn't turn the boss, and
     * {@link Aggro} leaves its target alone.
     */
    boolean followsAggro() {
        return true;
    }

    /** It starts. The signals and the white boss bar are already taken care of. */
    void begin() {}

    /** Every tick, from age 1. */
    void tick(int age) {}

    /**
     * It was hit and survived.
     *
     * @param lost the health the hit took, which may be 0
     */
    void hurt(DamageSource source, float lost) {}

    /** It is over. Undo anything it changed. */
    void end(Ending ending) {}

    /**
     * For {@link #end}: the boss's chunk is being unloaded, or the boss was taken out of the world.
     * Then {@link #end} may only change the boss itself. It must not read a block, which would load
     * the chunk again, nor move, add or remove an entity, the boss included: the server stops. What
     * needs the world has to wait until the boss is back and ticks again.
     */
    protected final boolean isLeaving() {
        return leaving;
    }

    /** From {@link MoveSet}, just before it ends. */
    final void leave() {
        leaving = true;
    }

    protected final ServerLevel level() {
        return (ServerLevel) mob.level();
    }

    protected final int age() {
        return age;
    }

    /** Ticks until it runs out. */
    protected final int remaining() {
        return endsAt - age;
    }

    /** Ends it this many ticks from now. The end signal comes half a second before. */
    protected final void setRemaining(int ticks) {
        endsAt = age + ticks;
    }

    protected final void extend(int ticks) {
        endsAt += ticks;
    }

    /** Ends it now, as broken rather than run out. */
    protected final void breakOpen() {
        broken = true;
    }

    /** All the health it has lost since the state began. */
    protected final float taken() {
        return taken;
    }

    /**
     * A distance meant for the boss at today's size, grown with the boss as it was when the state
     * began. So shrinking it during the state doesn't shrink its distances.
     */
    protected final double grown(double blocks) {
        return blocks * growth;
    }

    /** Plays this animation over and over, instead of idle and walking. Empty for none. */
    protected final void loop(String animation) {
        BossPoses.loop(mob, animation);
    }

    /** How bright the model's glowing parts are, from 0 to 1. It is 1 again after the state. */
    protected final void glow(float brightness) {
        BossPoses.glow(mob, brightness);
    }

    /**
     * Plays an animation once, then returns to the loop.
     *
     * @param strikeIn ticks until the second given for it in {@code BossModels}
     * @param ticks how long until the loop returns
     */
    protected final void play(String animation, int strikeIn, int ticks) {
        posed = BossPoses.play(mob, animation, strikeIn);
        posedUntil = age + ticks;
    }

    /** Like {@link #play}, but from {@link #end}. No move starts until it is done. */
    protected final void playAfter(String animation, int strikeIn, int ticks) {
        Mob boss = mob;
        int serial = BossPoses.play(boss, animation, strikeIn);
        Delayed.run(level(), ticks, () -> BossPoses.stop(boss, serial));
        Cooldowns.start(boss, MoveSet.PAUSE, ticks);
    }

    /** From {@link #end}: skips the rest that usually follows, so it may attack at once. */
    protected final void attackAtOnce() {
        Cooldowns.start(mob, MoveSet.PAUSE, 0);
    }

    /**
     * Starts one of its basic attacks now, for states that choose their own moments. The target may
     * be null to strike the way it faces. False if it can't.
     */
    protected final boolean useBasic(String move, @Nullable LivingEntity target) {
        return moves.useBasic(move, mob, values, target);
    }

    /**
     * Adds an entity, such as a block display, that is removed when the state ends. One that is
     * found in a saved world again, after a crash or an unload, is removed too.
     */
    protected final <T extends Entity> T place(T entity) {
        Temporary.add(level(), mob, entity);
        return entity;
    }

    final void start(MoveSet moves, Mob mob, Values values) {
        this.moves = moves;
        this.mob = mob;
        this.values = values;
        growth = moves.growth(mob);
        lastTick = mob.level().getGameTime();
        health = mob.getHealth();
        endsAt = length();
        signalStart();
        begin();
        applyControl();
    }

    /** One tick. Returns how it ended, or null while it goes on. */
    @Nullable
    final Ending advance() {
        lastTick = mob.level().getGameTime();
        age++;
        if (!broken) {
            tick(age);
        }
        health = mob.getHealth();
        if (broken) {
            return Ending.BROKEN;
        }
        if (age >= endsAt) {
            return Ending.RAN_OUT;
        }
        applyControl();
        if (posed != 0 && age >= posedUntil) {
            BossPoses.stop(mob, posed);
            posed = 0;
        }
        if (remaining() > WARNING_TICKS) {
            warned = false; // it was extended
        } else if (!warned) {
            warned = true;
            signalEnd();
        }
        return null;
    }

    final void wounded(DamageSource source) {
        float lost = Math.max(0, health - mob.getHealth());
        health = mob.getHealth();
        taken += lost;
        hurt(source, lost);
    }

    final void finish(Ending ending) {
        // Too sudden to have been warned of.
        if (ending == Ending.BROKEN && !warned) {
            signalEnd();
        }
        hold(false);
        loop("");
        glow(1);
        if (posed != 0) {
            BossPoses.stop(mob, posed);
        }
        Temporary.discardAll(mob);
        end(ending);
    }

    private void applyControl() {
        Control control = control();
        hold(control == Control.HELD);
        if (control == Control.STEERED) {
            Steering.hold(mob);
        }
    }

    private void hold(boolean held) {
        AttributeInstance weight = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (weight == null) {
            return;
        }
        if (!held) {
            weight.removeModifier(SlopMobAffixes.id("exposure_held"));
        } else if (!weight.hasModifier(SlopMobAffixes.id("exposure_held"))) {
            weight.addTransientModifier(
                    new AttributeModifier(
                            SlopMobAffixes.id("exposure_held"),
                            1,
                            AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private void signalStart() {
        Vec3 middle = mob.getBoundingBox().getCenter();
        double size = mob.getBbHeight() / 2;
        Fx.sound(level(), middle, SoundEvents.BELL_BLOCK, 3, 0.6);
        Fx.sound(level(), middle, SoundEvents.BELL_RESONATE, 2, 1.4);
        // Around it, never over it: how it falls is what players must see.
        Fx.ring(level(), GOLD.fading(2), middle, size * 1.4, 20, 0);
        Fx.burst(level(), ParticleTypes.END_ROD, middle, 16, size * 0.3, 0.3);
        Fx.ring(level(), GOLD.dust(2), mob.position().add(0, 0.2, 0), size * 1.5, 32, 0);
    }

    private void signalEnd() {
        Vec3 middle = mob.getBoundingBox().getCenter();
        Fx.sound(level(), middle, SoundEvents.BELL_BLOCK, 2, 1.6);
        Fx.burst(level(), GOLD.dust(1.5), middle, 20, mob.getBbHeight() * 0.3, 0);
    }
}
