package io.github.virtuouz.slop.bosses.entity;

import io.github.virtuouz.slop.bosses.config.GroupRules;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a boss does that the others don't: its fight. A kind names the class, and each boss in the
 * world gets its own object. All of this runs on the server.
 */
public class BossBehavior {
    /**
     * Whether its attacks come from its file and the {@code attack} package. If not, its {@link
     * #tick} is all there is.
     */
    public boolean hasFightFile() {
        return false;
    }

    /**
     * Whether the attacks of the form before go on in this one if no file is named for it. They
     * must not where they count on another body or behavior.
     */
    public boolean keepsAttacks() {
        return true;
    }

    /**
     * An attack was cut short by a restart, so that what it had changed was saved and nobody undoes
     * it. Puts the boss into the state it rests in.
     */
    public void tidy(Boss boss) {
        boss.loop("");
    }

    /**
     * Every tick once it has arrived, also while it is weak or gone: its attacks have moved, and
     * then it chooses the next. For keeping count of what an attack's {@code when} asks.
     */
    public void beforeChoice(Boss boss) {}

    /** Every tick in which it has a target and could attack, but no attack has hold of it. */
    public void waits(Boss boss) {}

    /**
     * Whether it is at something of its own that is no attack, such as a cry. Meanwhile the pause
     * stands still and no attack is drawn. What goes before all others can still come.
     */
    public boolean isOccupied(Boss boss) {
        return false;
    }

    /** Whether it also attacks by itself with {@code NoAI}, and not only by command. */
    public boolean attacksWithoutAi() {
        return false;
    }

    /** Whether it walks up to its target. */
    public boolean chases(Boss boss) {
        return true;
    }

    /**
     * Whether its body always looks where it is turned to, as for one that turns by itself and
     * strikes ahead. Others turn the way they walk, and their body follows the head. Asked in a
     * player's game too.
     */
    public boolean facesAhead() {
        return false;
    }

    /**
     * Starts one of its moves by name, for operators and tests.
     *
     * @return false if it has none of that name or can't now
     */
    public boolean perform(Boss boss, String move) {
        return false;
    }

    /** Every tick, also while it arrives or is weak. */
    public void tick(Boss boss) {}

    /**
     * It flies: the behavior moves it by itself in {@link #tick}, and it stays in the air as it
     * dies.
     */
    public boolean hovers() {
        return false;
    }

    /**
     * For a model with worn parts: how far it has come apart as it dies, or not yet come together
     * as it arrives, from 0 to 1. Asked by the drawing, in a player's game.
     */
    public float scattered(Boss boss, float partialTick) {
        return 0;
    }

    /**
     * It is becoming its next stage: as while it arrives nothing hurts it, and it stays where it is
     * and starts nothing.
     */
    public boolean changing(Boss boss) {
        return false;
    }

    /**
     * Every tick from when it is defeated until its body is gone, for what is seen and heard around
     * it. It must not show whether another life follows.
     *
     * @param tick from 1
     */
    public void dying(Boss boss, int tick) {}

    /** Where its drops and its experience fall. */
    public Vec3 dropsAt(Boss boss) {
        return boss.position();
    }

    /** Whether its parts are where its weak state has them, for an attack in which it kneels. */
    public boolean bows(Boss boss) {
        return boss.isWeak();
    }

    /**
     * Whether what the players see of it is all elsewhere, and this entity only stands for its
     * health and its fight: nobody sees it, aims at it, runs into it or hurts it, except through
     * its {@link #boxes parts}.
     */
    public boolean hasNoBody() {
        return false;
    }

    /**
     * A hitbox where the boss has it now.
     *
     * @param at the middle of its floor, in the world
     */
    public record PartBox(String name, Vec3 at, float width, float height) {}

    /** Centers in model space for parts whose animations already include the bow. */
    public Map<String, Vec3> partCenters(Boss boss) {
        return Map.of();
    }

    /** Where its parts are now, if the behavior says that rather than its kind. */
    @Nullable
    public List<PartBox> boxes(Boss boss) {
        return null;
    }

    /** From how far it notices players and shows them its bar, given what the settings say. */
    public double range(Boss boss, double usual) {
        return usual;
    }

    /** How long its body stays once it is defeated, given what it would be. */
    public int dyingTicks(Boss boss, int usual) {
        return usual;
    }

    /** Every tick in which its death is shown. */
    public void dying(Boss boss) {}

    /** It has finished arriving. */
    public void arrived(Boss boss) {}

    /**
     * Its health fell to the next threshold of the settings.
     *
     * @param phase how many it has passed, from 1
     */
    public void phaseChanged(Boss boss, int phase) {}

    /** Its stagger bar is full and no weak state has been for a while. */
    public void staggered(Boss boss) {
        boss.expose();
    }

    public void weakStarted(Boss boss) {}

    /** Also when it dies in the state. */
    public void weakEnded(Boss boss) {}

    /**
     * It stopped reviving its followers.
     *
     * @param done they are up again; false if it was broken off
     */
    public void reviveEnded(Boss boss, boolean done) {}

    /** What the thread is made of, from the boss to the follower it is raising. */
    public ParticleOptions reviveThread() {
        return ParticleTypes.SOUL_FIRE_FLAME;
    }

    /** What counts for a group that fights it, given the config's rules for all bosses. */
    public GroupRules rules(Boss boss, GroupRules usual) {
        return usual;
    }

    /** What a hit takes from it, given what it would take. */
    public float damageTaken(Boss boss, float amount) {
        return amount;
    }

    /** The same, for one to whom it matters what hit it. */
    public float damageTaken(Boss boss, DamageSource source, float amount) {
        return damageTaken(boss, amount);
    }

    /**
     * One of its lives has ended, its last one or not, and only its death is left to show. Stop
     * whatever still attacks. It must not show which of the two it is.
     */
    public void lifeEnded(Boss boss) {}

    // A fight can go on over several bodies, also of different kinds. What concerns all of it is
    // told to the behavior of the boss it began with, if need be to a new object that has seen
    // nothing of the fight. Know it by Boss.fightId().

    /**
     * It was defeated: its last life has ended, and its fight is won. After {@link #lifeEnded}.
     *
     * @param boss the last body
     */
    public void died(Boss boss) {}

    /**
     * Its fight was lost between two lives or in a later one. Usually its first life is then back
     * at its home.
     *
     * @param last the body it has, after its {@link #reset}, or null between two lives
     * @return false if nobody is to come back. Then the last body has to be on its way out
     */
    public boolean startsOver(ServerLevel level, UUID fight, @Nullable Boss last) {
        return true;
    }

    /** Its fight was called off between two lives, neither won nor lost, as by a command. */
    public void calledOff(ServerLevel level, UUID fight) {}

    /** Nobody was left, and it gave up. Undo what the fight changed. */
    public void reset(Boss boss) {}

    /**
     * A projectile hit one of its parts.
     *
     * @param part the part's name in the boss's layout
     */
    public void projectileHit(Boss boss, String part, Projectile projectile) {}

    /**
     * It leaves the world without dying, such as when its chunk unloads. The game is going through
     * the chunk's entities then: reading a block or taking an entity away now stops the server, so
     * that has to wait for a later task of the server.
     */
    public void removed(Boss boss) {}

    /** For what has to survive a restart. */
    public void save(CompoundTag tag) {}

    public void load(CompoundTag tag) {}
}
