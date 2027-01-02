package io.github.virtuouz.slop.bosses.attack;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.bosses.follower.Followers;
import io.github.virtuouz.slop.core.api.combat.BossBlows;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An attack that is being made. It is a new object each time, so that it can keep what it needs in
 * its fields.
 *
 * <p>It gets ready, warns, strikes, and holds the echo. Then it {@link #letGo lets go} of the boss,
 * who can go on to the next one while something of this one is still there, and at last it is
 * {@link #finish finished}.
 *
 * <p>Whatever it changes on the boss goes through {@link #own}, and whatever it puts into the world
 * through {@link #summon}. Both are undone however it ends, so {@link #ended} is rarely needed.
 *
 * @param <S> its own numbers
 */
public abstract class Attack<S> {
    /** What an attack is made from. */
    public record Start<S>(Attacks attacks, AttackEntry entry, S settings) {}

    protected final Attacks attacks;
    protected final Boss boss;
    protected final ServerLevel level;
    protected final S settings;

    /** The boss's phase when it began, from 1. */
    protected final int phase;

    /** Ticks since it began. */
    protected int tick;

    private final AttackEntry entry;
    private final Set<String> reserved;
    private final List<Cue> cues = new ArrayList<>();
    private final Deque<Runnable> undo = new ArrayDeque<>();
    private final List<Entity> summoned = new ArrayList<>();
    private String clip = "";
    private final boolean ordered;
    private int openedAt = -1;
    private boolean free;
    private boolean finished;
    @Nullable private Ending over;

    protected Attack(Start<S> start) {
        attacks = start.attacks();
        entry = start.entry();
        settings = start.settings();
        boss = attacks.boss();
        level = (ServerLevel) boss.level();
        phase = boss.phase() + 1;
        ordered = attacks.isOrdering();
        reserved = new HashSet<>(entry.kind().reserves());
    }

    /**
     * It begins. This is the place to set its {@link #cue cues}.
     *
     * @return false if there is no way to, such as no ground. It is as if it had never been
     */
    protected abstract boolean begin();

    /** Each tick from 1, after the cues of that tick. */
    protected void act() {}

    /** It is over, before everything it owns is undone. */
    protected void ended(Ending ending) {}

    /** Whether the boss stays where it is meanwhile. */
    protected boolean still() {
        return true;
    }

    /** Whether the boss goes on turning to its target. */
    protected boolean turns() {
        return true;
    }

    /**
     * The boss lost health.
     *
     * @param part which further hitbox was hit, or null for its own. Also null for a projectile, of
     *     which {@link #projectileHit} tells just before
     */
    protected void bossHurt(@Nullable String part, DamageSource source, float lost) {}

    /** A projectile hit one of the boss's further hitboxes. */
    protected void projectileHit(String part, Projectile projectile) {}

    /** What it needs to begin again after a restart, for a kind that does. */
    protected void save(CompoundTag tag) {}

    /** Instead of {@link #begin}, after a restart. It has to warn again before it hurts anybody. */
    protected boolean resume(CompoundTag tag) {
        return begin();
    }

    /**
     * Whether it goes on through this at the moment. Only asked about what its kind {@link
     * AttackKind#survives survives}.
     */
    protected boolean survives(Ending ending) {
        return true;
    }

    /**
     * The boss stopped raising its followers.
     *
     * @param done they are up again; false if it was broken off
     */
    protected void reviveEnded(boolean done) {}

    // What happens when

    /** A blow in the tick counted from the start of the attack. Also during the attack. */
    protected final Cue cue(int hit) {
        Cue cue = new Cue(this, Math.max(hit, tick), tick);
        cues.add(cue);
        return cue;
    }

    /** Anything else at a certain tick. */
    protected final void at(int when, Runnable what) {
        cue(when).hit(what);
    }

    protected static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    /** It no longer needs the boss, except for these: what is left of it goes on by itself. */
    protected final void letGo(String... butKeeps) {
        reserved.retainAll(Set.of(butKeeps));
        if (!free) {
            free = true;
            attacks.letGo(this);
        }
    }

    /**
     * The same, with another pause than the usual one after it.
     *
     * @param pause in ticks, which count from this tick on
     */
    protected final void letGoFor(int pause, String... butKeeps) {
        letGo(butKeeps);
        attacks.pauseFor(pause);
    }

    /** In ticks, from this attack to the next, as the file has it. */
    protected final int pauseAfter() {
        return attacks.pauseAfter(entry);
    }

    /** Begun by a command, and not because it was its turn. */
    protected final boolean isOrdered() {
        return ordered;
    }

    /** The file says that it doesn't come by itself. */
    protected final boolean isOff() {
        return entry.off();
    }

    /**
     * From now on attacks can come that the file has {@code during} this one. They may use what
     * this one has of the boss, and end with it.
     */
    protected final void open() {
        openedAt = tick;
    }

    /** From now on none can come during this one. */
    protected final void close() {
        openedAt = -1;
    }

    /** The same as {@link #finishNow}, and the next one begins at once if there is no pause. */
    protected final void goOn() {
        attacks.goOnFrom(this);
    }

    /** It is over here and now, having run its course. */
    protected final void finishNow() {
        attacks.finishNow(this);
    }

    /** It is over, from the end of this tick on. */
    protected final void finish() {
        finished = true;
    }

    /** It is broken off here and now, as if an operator stopped it. */
    protected final void breakOff() {
        attacks.breakOff(this);
    }

    // The boss's body

    /** Plays a clip once, at its own speed. For one with a blow in it use {@link Cue#clip}. */
    protected final void play(Clip played) {
        play(played, 1);
    }

    final void play(Clip played, float pace) {
        if (!isOver()) {
            clip = played.name();
            boss.play(clip, played.ticksAt(pace), pace);
        }
    }

    /**
     * Repeats a clip from now on, until {@link #endLoop} or the end of the attack. One that plays
     * once goes before it, so an opening clip can still be on its way.
     */
    protected final void loop(String name) {
        boss.loop(name);
        own(() -> endLoop(name));
    }

    /** The same from one tick to another, whatever length the settings give it. */
    protected final void loop(String name, int from, int to) {
        at(from, () -> loop(name));
        at(Math.max(from, to), () -> endLoop(name));
    }

    protected final void endLoop(String name) {
        if (boss.loop().equals(name)) {
            boss.loop("");
        }
    }

    /** Where one of the boss's hitboxes is, or its own place. */
    protected final Vec3 part(String name) {
        BossPart part = boss.part(name);
        return part == null ? boss.position() : part.getBoundingBox().getCenter();
    }

    // What it leaves behind

    /**
     * How to undo something it did to the boss or the world. It is called once when the attack is
     * over, however it ends, the last one first.
     */
    protected final void own(Runnable back) {
        if (isOver()) {
            back.run();
        } else {
            undo.addFirst(back);
        }
    }

    /**
     * Puts something into the world. It is taken away again if the attack is broken off. After an
     * attack that ran its course it stays for as long as it lasts by itself.
     */
    protected final <E extends Entity> E summon(E entity, Vec3 at) {
        entity.moveTo(at.x, at.y, at.z, entity.getYRot(), entity.getXRot());
        if (over == null || over == Ending.WHOLE) {
            level.addFreshEntity(entity);
            summoned.add(entity);
        }
        return entity;
    }

    /**
     * Shows something to the players for so many ticks, or until the attack is broken off.
     *
     * @param kind which painter draws it
     * @param shape the numbers that one needs
     */
    protected final AttackEffect show(
            ResourceLocation kind, Vec3 at, int ticks, CompoundTag shape) {
        AttackEffect effect = AttackEffects.type().create(level);
        effect.set(boss, kind, shape, ticks);
        return summon(effect, at);
    }

    // Whom it hits

    /** Those it is aimed at, as its {@code aim} says. Empty if nobody is there. */
    protected final List<LivingEntity> prey() {
        return attacks.prey(entry.aim());
    }

    /** All in the fight, the boss's target first. */
    protected final List<LivingEntity> everyone() {
        return attacks.prey(Fight.Pick.ALL);
    }

    /** Everyone in the box that a boss's attacks may hurt: not its own side, nor other bosses. */
    protected final List<LivingEntity> victims(AABB box) {
        return level.getEntitiesOfClass(
                LivingEntity.class,
                box,
                each ->
                        each.isAlive()
                                && !each.isSpectator()
                                && !(each instanceof Boss)
                                && !Followers.sameSide(boss, each));
    }

    /**
     * @param type one of the kind's damage types, which has its own death message
     * @param from what it comes from, for shields and knockback; null for the boss
     * @return whether it hurt
     */
    protected final boolean hurt(
            LivingEntity victim, ResourceLocation type, double amount, @Nullable Entity from) {
        if (boss.terrain().mobile(boss) && !attacks.clear(settings, boss.position(), victim)) {
            return false;
        }
        var holder =
                level.registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, type));
        String blow =
                type.equals(MoveAttack.DAMAGE)
                        ? "slop_bosses:" + boss.kind().name() + "/" + entry.name()
                        : type.toString();
        return BossBlows.strike(
                boss,
                blow,
                tick,
                () ->
                        victim.hurt(
                                new DamageSource(holder, from == null ? boss : from, boss),
                                (float) amount));
    }

    /**
     * Takes something out of the world as the attack is broken off. While a chunk is unloaded the
     * game goes through all that is in it, and nothing may leave it then: it has to wait a moment.
     */
    protected final void takeAway(Ending ending, Runnable what) {
        if (ending == Ending.UNLOADED) {
            level.getServer().tell(new TickTask(level.getServer().getTickCount(), what));
        } else {
            what.run();
        }
    }

    /** Throws someone away from a place, a little upward. */
    protected static void fling(LivingEntity victim, Vec3 from, double strength) {
        Vec3 way = victim.position().subtract(from).multiply(1, 0, 1);
        way = way.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : way.normalize();
        victim.push(way.x * strength, 0.25 + 0.2 * strength, way.z * strength);
        victim.hurtMarked = true;
    }

    protected final void sound(Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    /** It has let go of the boss. */
    protected final boolean isFree() {
        return free;
    }

    // For the engine

    final AttackEntry entry() {
        return entry;
    }

    final Set<String> reserved() {
        return reserved;
    }

    /** Ticks since it opened, or -1. */
    final int openFor() {
        return openedAt < 0 ? -1 : tick - openedAt;
    }

    final boolean isOver() {
        return over != null;
    }

    /** Begins, or begins again. */
    final boolean start(@Nullable CompoundTag saved) {
        if (!(saved == null ? begin() : resume(saved))) {
            return false;
        }
        runCues();
        return true;
    }

    /** A tick of it. Returns whether it has finished. */
    final boolean step() {
        tick++;
        runCues();
        if (!isOver()) {
            act();
        }
        return finished && !isOver();
    }

    private void runCues() {
        // Cues may add others, also for this tick.
        for (int i = 0; i < cues.size() && !isOver(); ) {
            if (cues.get(i).run(tick)) {
                cues.remove(i);
            } else {
                i++;
            }
        }
    }

    final void end(Ending ending) {
        if (isOver()) {
            return;
        }
        ended(ending);
        over = ending;
        undo.forEach(Runnable::run);
        undo.clear();
        if (ending != Ending.WHOLE) {
            takeAway(ending, () -> summoned.forEach(Entity::discard));
            if (!clip.isEmpty() && boss.animation().equals(clip)) {
                boss.stopAnimation();
            }
        }
        reserved.clear();
    }
}
