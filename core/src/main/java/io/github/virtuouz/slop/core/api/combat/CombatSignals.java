package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.Guard;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** What happens in a fight. The combat engine fires these on the server, other mods listen. */
public final class CombatSignals {
    public static final Event<Hit> HIT =
            EventFactory.createArrayBacked(
                    Hit.class,
                    listeners ->
                            (attacker, target, damage, heavy, swing) -> {
                                for (Hit listener : listeners) {
                                    Guard.run(
                                            listener,
                                            () ->
                                                    listener.onHit(
                                                            attacker, target, damage, heavy,
                                                            swing));
                                }
                            });

    /** A block that let part of the damage through. */
    public static final Event<Block> BLOCK = blockEvent();

    /** A block timed so well that no damage got through. Doesn't also fire {@link #BLOCK}. */
    public static final Event<Block> PERFECT_BLOCK = blockEvent();

    /** A player starts to swing, whatever it hits later. */
    public static final Event<Swing> SWING =
            EventFactory.createArrayBacked(
                    Swing.class,
                    listeners ->
                            (attacker, heavy) -> {
                                for (Swing listener : listeners) {
                                    Guard.run(listener, () -> listener.onSwing(attacker, heavy));
                                }
                            });

    public static final Event<Roll> ROLL =
            EventFactory.createArrayBacked(
                    Roll.class,
                    listeners ->
                            (player, start, direction) -> {
                                for (Roll listener : listeners) {
                                    Guard.run(
                                            listener,
                                            () -> listener.onRoll(player, start, direction));
                                }
                            });

    /** The last roll is over, or was broken off by death or another world. Once for each roll. */
    public static final Event<RollEnd> ROLL_END =
            EventFactory.createArrayBacked(
                    RollEnd.class,
                    listeners ->
                            player -> {
                                for (RollEnd listener : listeners) {
                                    Guard.run(listener, () -> listener.onRollEnd(player));
                                }
                            });

    /**
     * An enemy fell as if it had died, but it will be back: a boss between two of its lives. For
     * what should happen as after a death, such as the effects of weapons. It is no kill: whatever
     * gives loot or counts the defeated goes by Fabric's {@code AFTER_DEATH}, which isn't told of
     * it. Unlike the others, this fires without a combat engine too.
     */
    public static final Event<Felled> FELLED =
            EventFactory.createArrayBacked(
                    Felled.class,
                    listeners ->
                            (entity, source) -> {
                                for (Felled listener : listeners) {
                                    Guard.run(listener, () -> listener.onFelled(entity, source));
                                }
                            });

    /**
     * A heavy blow broke off what an ordinary creature was doing. The engine has stopped its goals;
     * a mod whose creatures act by other means stops those here. Never comes for a boss.
     */
    public static final Event<Interrupted> INTERRUPTED =
            EventFactory.createArrayBacked(
                    Interrupted.class,
                    listeners ->
                            (mob, by) -> {
                                for (Interrupted listener : listeners) {
                                    Guard.run(listener, () -> listener.onInterrupted(mob, by));
                                }
                            });

    /** A player's weapon ability begins. Comes once, before what it sets off. */
    public static final Event<Ability> ABILITY =
            EventFactory.createArrayBacked(
                    Ability.class,
                    listeners ->
                            (player, ability) -> {
                                for (Ability listener : listeners) {
                                    Guard.run(listener, () -> listener.onAbility(player, ability));
                                }
                            });

    private CombatSignals() {}

    /** True when the combat engine is installed. Without it nothing fires these events. */
    public static boolean isActive() {
        return FabricLoader.getInstance().isModLoaded("slop_combat");
    }

    private static Event<Block> blockEvent() {
        return EventFactory.createArrayBacked(
                Block.class,
                listeners ->
                        (defender, source, prevented) -> {
                            for (Block listener : listeners) {
                                Guard.run(
                                        listener,
                                        () -> listener.onBlock(defender, source, prevented));
                            }
                        });
    }

    @FunctionalInterface
    public interface Hit {
        /**
         * @param damage the damage dealt
         * @param heavy a heavy attack, not a light one
         * @param swing the swing's number in its combo
         */
        void onHit(
                LivingEntity attacker, LivingEntity target, float damage, boolean heavy, int swing);
    }

    @FunctionalInterface
    public interface Block {
        /**
         * @param prevented the damage the block kept off
         */
        void onBlock(LivingEntity defender, DamageSource source, float prevented);
    }

    @FunctionalInterface
    public interface Swing {
        void onSwing(ServerPlayer attacker, boolean heavy);
    }

    @FunctionalInterface
    public interface Roll {
        void onRoll(ServerPlayer player, Vec3 start, Vec3 direction);
    }

    @FunctionalInterface
    public interface RollEnd {
        void onRollEnd(ServerPlayer player);
    }

    @FunctionalInterface
    public interface Felled {
        void onFelled(LivingEntity entity, DamageSource source);
    }

    @FunctionalInterface
    public interface Interrupted {
        void onInterrupted(Mob mob, ServerPlayer by);
    }

    @FunctionalInterface
    public interface Ability {
        /**
         * @param ability the ID of its file
         */
        void onAbility(ServerPlayer player, ResourceLocation ability);
    }
}
