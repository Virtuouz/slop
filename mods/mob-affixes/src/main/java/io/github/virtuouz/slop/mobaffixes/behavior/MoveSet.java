package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.Nullable;

/**
 * A titled miniboss's own attacks, used one at a time. Attacks aren't saved, so one that was cut
 * short by a restart or an unloaded chunk is simply gone.
 */
class MoveSet implements Behavior {
    private static final AttachmentType<Attack> ATTACK =
            AttachmentRegistry.create(SlopMobAffixes.id("attack"));
    private static final AttachmentType<Boolean> ENRAGED =
            AttachmentRegistry.create(SlopMobAffixes.id("enraged"));
    private static final String PAUSE = "move.pause";
    private static final float TURN_DEGREES = 12;

    private final List<Move> moves;
    private final AttributeModifier size;

    /**
     * @param size how much larger than the normal mob it is, to fit its model
     * @param moves the ones to prefer come first
     */
    MoveSet(double size, List<Move> moves) {
        this.moves = moves;
        this.size =
                new AttributeModifier(
                        SlopMobAffixes.id("boss_size"),
                        size - 1,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    static void register() {
        // Loading the class registers the attachments.
    }

    /** While this is true the mob stands still and its normal AI waits. */
    public static boolean isAttacking(Mob mob) {
        return mob.hasAttached(ATTACK);
    }

    static boolean isEnraged(Mob mob) {
        return mob.hasAttached(ENRAGED);
    }

    @Override
    public void tick(Mob mob, Values values) {
        AttributeInstance scale = mob.getAttribute(Attributes.SCALE);
        if (scale != null && !scale.hasModifier(size.id())) {
            scale.addTransientModifier(size);
        }
        updateRage(mob, values);

        Attack attack = mob.getAttached(ATTACK);
        long now = mob.level().getGameTime();
        if (attack != null && now - attack.lastTick > 1) {
            // Its chunk stopped ticking. Finishing now would strike without a warning.
            end(attack);
            return;
        }
        if (attack != null) {
            attack.lastTick = now;
            advance(attack, (int) (now - attack.start));
        } else {
            choose(mob, values);
        }
    }

    private static void updateRage(Mob mob, Values values) {
        boolean enraged = mob.getHealth() < mob.getMaxHealth() * values.get("enrage_health");
        if (enraged == isEnraged(mob)) {
            return;
        }
        mob.setAttached(ENRAGED, enraged ? true : null);
        BossPoses.update(mob);
        if (enraged && mob.level() instanceof ServerLevel level) {
            mob.playSound(SoundEvents.RAVAGER_ROAR, 2, 0.6F);
            level.sendParticles(
                    ParticleTypes.ANGRY_VILLAGER,
                    mob.getX(),
                    mob.getEyeY(),
                    mob.getZ(),
                    12,
                    .6,
                    .5,
                    .6,
                    0);
        }
    }

    private void choose(Mob mob, Values values) {
        LivingEntity target = mob.getTarget();
        if (target == null
                || target.level() != mob.level()
                || !Effects.canAffect(target)
                || !Cooldowns.ready(mob, PAUSE)) {
            return;
        }
        for (Move move : moves) {
            if (Cooldowns.ready(mob, key(move))
                    && move.suits(mob, target, values)
                    && mob.hasLineOfSight(target)) {
                start(move, mob, values, target);
                return;
            }
        }
    }

    /** Starts a move if the mob is free and the move is ready. */
    final boolean tryStart(Move move, Mob mob, Values values) {
        if (isAttacking(mob) || !Cooldowns.ready(mob, PAUSE) || !Cooldowns.ready(mob, key(move))) {
            return false;
        }
        start(move, mob, values, mob.getTarget());
        return true;
    }

    private static void start(Move move, Mob mob, Values values, @Nullable LivingEntity target) {
        Attack attack = new Attack(move, mob, values, target);
        mob.setAttached(ATTACK, attack);
        mob.getNavigation().stop();
        Cooldowns.start(mob, key(move), values.ticks(move.name() + "_cooldown_seconds"));
        BossPoses.play(mob, move.name(), attack.windUp);
        move.begin(attack);
    }

    static String key(Move move) {
        return "move." + move.name();
    }

    private void advance(Attack attack, int tick) {
        if (tick < attack.windUp) {
            if (attack.reachable()) {
                face(attack.mob, attack.target);
            }
            attack.move.warn(attack, tick);
        } else if (tick == attack.windUp) {
            attack.move.strike(attack);
        } else {
            attack.move.follow(attack, tick - attack.windUp);
        }
        if (tick >= attack.windUp + attack.move.recovery(attack)) {
            end(attack);
        }
    }

    private static void end(Attack attack) {
        Mob mob = attack.mob;
        mob.removeAttached(ATTACK);
        BossPoses.stop(mob);
        Cooldowns.start(mob, PAUSE, Math.max(20, attack.values.ticks("pause_seconds")));
    }

    @Override
    public void onDeath(Mob mob, DamageSource source, Values values) {
        mob.removeAttached(ATTACK);
        BossPoses.stop(mob);
    }

    private static void face(Mob mob, LivingEntity target) {
        mob.lookAt(target, TURN_DEGREES, 30);
        mob.setYHeadRot(mob.getYRot());
        mob.setYBodyRot(mob.getYRot());
    }
}
