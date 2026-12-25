package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import io.github.virtuouz.slop.bosses.follower.Followers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One of Bula's attacks, as it is being made: a page of his book. It is a new object each time. The
 * instrument wakes when it begins and falls asleep when it ends, whichever way it does.
 */
abstract class Attack {
    final BulaFight fight;
    final Boss boss;
    final ServerLevel level;
    final BulaConfig config;

    /** Ticks since it began. */
    int tick;

    private final List<Spell> spells = new ArrayList<>();
    private boolean done;

    Attack(BulaFight fight, Boss boss) {
        this.fight = fight;
        this.boss = boss;
        level = (ServerLevel) boss.level();
        config = fight.config();
    }

    /** What wakes for it, or null. */
    @Nullable
    abstract Instrument instrument();

    abstract void begin();

    /** Each tick after {@link #begin}, from 1. */
    abstract void act();

    /**
     * It is over: by {@link #finish}, or because he fell weak, died or left.
     *
     * @param whole it came to its own end
     */
    void ended(boolean whole) {}

    /** Whether he hangs still meanwhile, rather than drifting after his target. */
    boolean still() {
        return true;
    }

    /** Whether he goes on turning to his target. */
    boolean turns() {
        return true;
    }

    final void finish() {
        done = true;
    }

    final boolean isDone() {
        return done;
    }

    final void end(boolean whole) {
        ended(whole);
        // What was started and broken off mustn't stay and look as if it still hurt.
        if (!whole) {
            spells.forEach(Spell::discard);
        }
    }

    static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    final Spell show(Spell.Kind kind, Vec3 at, int ticks, CompoundTag shape) {
        Spell spell = BulaSpells.type().create(level);
        spell.set(boss, kind, shape, ticks);
        spell.moveTo(at.x, at.y, at.z, 0, 0);
        level.addFreshEntity(spell);
        spells.add(spell);
        return spell;
    }

    /** Everyone in the box his attacks may hurt: not him, his parts, or whoever only looks on. */
    final List<LivingEntity> victims(AABB box) {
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
     * @param type the damage type's name, which has the attack's own death message
     * @param from what it comes from, for shields and for whoever is thrown; null for him
     */
    final boolean hurt(LivingEntity victim, String type, double amount, @Nullable Spell from) {
        var kind = ResourceKey.create(Registries.DAMAGE_TYPE, SlopBosses.id(type));
        var holder =
                level.registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(kind);
        return victim.hurt(
                new DamageSource(holder, from == null ? boss : from, boss), (float) amount);
    }

    /** Throws someone away from a place, a little upward. */
    static void fling(LivingEntity victim, Vec3 from, double strength) {
        Vec3 way = victim.position().subtract(from).multiply(1, 0, 1);
        way = way.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : way.normalize();
        victim.push(way.x * strength, 0.25 + 0.2 * strength, way.z * strength);
        victim.hurtMarked = true;
    }

    final void sound(Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    /** Where a hitbox of his is. */
    final Vec3 part(String name) {
        BossPart part = boss.part(name);
        return part == null ? boss.position() : part.getBoundingBox().getCenter();
    }
}
