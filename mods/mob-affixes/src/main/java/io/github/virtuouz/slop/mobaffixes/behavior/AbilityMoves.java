package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.raid.Raider;

/**
 * Runs a mob's active abilities, one at a time and never two close together. In between, the mob
 * fights with its own AI. Unlike a boss's {@link MoveSet} there is no size change, enrage or weak
 * state. Nothing here is saved, so an ability cut short by a restart is simply gone.
 */
final class AbilityMoves {
    private static final AttachmentType<Attack> ATTACK =
            AttachmentRegistry.create(SlopMobAffixes.id("ability_attack"));
    private static final AttachmentType<Long> HELD_UNTIL =
            AttachmentRegistry.create(SlopMobAffixes.id("ability_held_until"));

    private static final String PAUSE = "ability.pause";
    private static final int LEAST_PAUSE = 60;

    private AbilityMoves() {}

    static void register() {
        // Loading the class registers the attachments.
    }

    static boolean isAttacking(Mob mob) {
        return mob.hasAttached(ATTACK);
    }

    /** In an ability or held by one, so it must stand still. */
    static boolean isBusy(Mob mob) {
        return isAttacking(mob) || isHeld(mob);
    }

    static boolean isHeld(Mob mob) {
        Long until = mob.getAttached(HELD_UNTIL);
        return until != null && mob.level().getGameTime() < until;
    }

    /**
     * For a state such as lying in a grave: cuts any ability short, then the mob stands still and
     * starts none for this long.
     */
    static void hold(Mob mob, int ticks) {
        cancel(mob);
        mob.getNavigation().stop();
        mob.setAttached(HELD_UNTIL, mob.level().getGameTime() + ticks);
    }

    /** Ends a {@link #hold} early. */
    static void release(Mob mob) {
        if (mob.removeAttached(HELD_UNTIL) != null) {
            rest(mob, LEAST_PAUSE);
        }
    }

    static void tick(Mob mob) {
        Long until = mob.getAttached(HELD_UNTIL);
        if (until != null) {
            if (mob.level().getGameTime() < until) {
                return;
            }
            release(mob);
        }
        Attack attack = mob.getAttached(ATTACK);
        if (attack == null) {
            choose(mob);
            return;
        }
        long now = mob.level().getGameTime();
        if (now - attack.lastTick > 1) {
            cancel(mob); // its chunk stopped ticking, and finishing would strike without a warning
            return;
        }
        attack.lastTick = now;
        boolean over = attack.step((int) (now - attack.start));
        // The move itself may have killed or held the mob, which already ended it.
        if (over && mob.getAttached(ATTACK) == attack) {
            cancel(mob);
        }
    }

    private static void choose(Mob mob) {
        LivingEntity target = mob.getTarget();
        if (target == null
                || (AffixedMobs.get(mob).tier().isMiniboss() && !BossBlows.mayTarget(target))
                || !Cooldowns.ready(mob, PAUSE)
                || !mayUseOn(mob, target)) {
            return;
        }
        List<Keyword> ready = new ArrayList<>();
        for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
            Ability ability = Abilities.get(keyword);
            if (ability != null
                    && ability.move() != null
                    && Cooldowns.ready(mob, MoveSet.key(ability.move()))
                    && ability.move().suits(mob, target, new Values(keyword))) {
                ready.add(keyword);
            }
        }
        if (!ready.isEmpty() && !isAtWork(mob) && mob.hasLineOfSight(target)) {
            Keyword keyword = ready.get(mob.getRandom().nextInt(ready.size()));
            Move move = Abilities.get(keyword).move();
            Values values = new Values(keyword);
            LivingEntity aim =
                    Picks.instead(
                            mob,
                            target,
                            values,
                            move,
                            foe ->
                                    (!AffixedMobs.get(mob).tier().isMiniboss()
                                                    || BossBlows.mayTarget(foe))
                                            && move.suits(mob, foe, values));
            start(mob, move, values, aim, target);
        }
    }

    private static boolean mayUseOn(Mob mob, LivingEntity target) {
        return target.level() == mob.level()
                && Effects.canAffect(target)
                && mob.canAttack(target)
                && !mob.isAlliedTo(target)
                // Witches in raids target raiders to help them.
                && !(mob instanceof Raider && target instanceof Raider);
    }

    /** In the middle of something of its own, which players have to see. */
    private static boolean isAtWork(Mob mob) {
        return mob instanceof Creeper creeper && (creeper.getSwellDir() > 0 || creeper.isIgnited())
                || mob instanceof Witch witch && witch.isDrinkingPotion()
                || mob instanceof SpellcasterIllager caster && caster.isCastingSpell();
    }

    /** Starts an ability by name even if it is resting, for tests and the command. */
    static boolean force(Mob mob, String name) {
        if (isBusy(mob)) {
            return false;
        }
        for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
            Ability ability = Abilities.get(keyword);
            if (ability != null && ability.move() != null && keyword.id().equals(name)) {
                LivingEntity target = mob.getTarget();
                start(mob, ability.move(), new Values(keyword), target, target);
                return true;
            }
        }
        return false;
    }

    /**
     * @param main the mob's own target, which {@code aim} may differ from
     */
    private static void start(
            Mob mob, Move move, Values values, LivingEntity aim, LivingEntity main) {
        Attack attack = new Attack(move, mob, values, aim, 1);
        mob.setAttached(ATTACK, attack);
        mob.getNavigation().stop();
        Cooldowns.start(mob, MoveSet.key(move), values.ticks(move.name() + "_cooldown_seconds"));
        attack.start(main);
    }

    /** Ends the running ability, if there is one. */
    private static void cancel(Mob mob) {
        Attack attack = mob.removeAttached(ATTACK);
        if (attack == null) {
            return;
        }
        attack.end();
        BossPoses.stop(mob);
        rest(mob, attack.values.ticks(attack.move.name() + "_pause_seconds"));
    }

    private static void rest(Mob mob, int ticks) {
        Cooldowns.start(mob, PAUSE, Math.max(LEAST_PAUSE, ticks));
    }

    /** It died or is being unloaded. */
    static void end(Mob mob) {
        cancel(mob);
        mob.removeAttached(HELD_UNTIL);
        if (AffixedMobs.get(mob).keywords().stream().anyMatch(k -> Abilities.get(k) != null)) {
            Temporary.discardAll(mob);
        }
    }
}
