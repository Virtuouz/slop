package io.github.virtuouz.slop.combat.impl.ability;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.CombatStates;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.combat.OneBlow;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The states that bodies have just now, on the server. Nothing of it is saved, and nothing is set
 * on a body: a body without a state costs one look into an empty map.
 */
public final class States {
    /**
     * Draws what a state looks like. The effects engine will; until then nothing does. Only ever a
     * picture: what a state does never depends on it.
     */
    public interface Look {
        /** A state with an effect begins on a holder. Returns what {@link #end} is given. */
        @Nullable
        Object begin(LivingEntity holder, ResourceLocation effect);

        /**
         * @param count how high the state counts now
         * @param left how many ticks it lasts from now, or -1 with its move
         */
        void tell(Object shown, int count, int left);

        void end(Object shown);

        /** An ability plays an effect once. */
        void once(LivingEntity on, ResourceLocation effect);
    }

    private static final Look UNSEEN =
            new Look() {
                @Override
                public Object begin(LivingEntity holder, ResourceLocation effect) {
                    return null;
                }

                @Override
                public void tell(Object shown, int count, int left) {}

                @Override
                public void end(Object shown) {}

                @Override
                public void once(LivingEntity on, ResourceLocation effect) {}
            };

    private static volatile Look look = UNSEEN;

    private static final class Held {
        final ResourceLocation id;
        final StateKind kind;
        // Only for a state that counts for each giver.
        @Nullable final UUID giver;
        // It lasts as long as this player's ability's move.
        @Nullable UUID move;
        // On its own player: it ends without this kind of weapon in the hand.
        @Nullable ResourceLocation weapon;
        int count;
        // The server's tick at which it is over. Not asked with a move.
        long until;
        double blows;
        @Nullable Object blow;
        boolean spent;
        @Nullable Object shown;

        Held(ResourceLocation id, StateKind kind, @Nullable UUID giver) {
            this.id = id;
            this.kind = kind;
            this.giver = giver;
        }
    }

    private static final Map<LivingEntity, List<Held>> BODIES = new IdentityHashMap<>();
    private static final Set<ResourceLocation> MISSING = new HashSet<>();

    private States() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick(server.getTickCount()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            BODIES.clear();
            MISSING.clear();
        });
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> struck(attacker));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((body, source, base, taken, blocked) -> {
            if (taken > 0 && !blocked) {
                hurt(body);
            }
        });
        CombatStates.provide(
                new CombatStates.Engine() {
                    @Override
                    public int give(LivingEntity body, ResourceLocation state, ServerPlayer by) {
                        return States.give(
                                body, state, by, by == null ? null : AbilityData.kind(by), false);
                    }

                    @Override
                    public int count(LivingEntity body, ResourceLocation state, ServerPlayer by) {
                        return States.count(body, state, by);
                    }

                    @Override
                    public int take(LivingEntity body, ResourceLocation state, ServerPlayer by) {
                        return States.take(body, state, by);
                    }
                });
    }

    /** For the effects engine: draws states from now on. */
    public static void show(Look with) {
        look = Objects.requireNonNull(with);
    }

    static Look look() {
        return look;
    }

    private static long now(LivingEntity body) {
        return body.level().getServer().getTickCount();
    }

    /**
     * Gives a state, or renews it and counts one higher.
     *
     * @param by who gives it, or null. A player gives one only to themselves and to those they may
     *     hurt
     * @param weapon the kind of weapon it comes from, which a state on its own player ends with
     * @param move whether an ability's move of the giver runs, which a state may last as long as
     * @return how high it counts now, or 0 if it wasn't given
     */
    public static int give(
            LivingEntity body,
            ResourceLocation id,
            @Nullable ServerPlayer by,
            @Nullable ResourceLocation weapon,
            boolean move) {
        if (body.level().isClientSide() || !body.isAlive() || body.isRemoved()) {
            return 0;
        }
        StateKind kind = AbilityData.state(body.level().registryAccess(), id).orElse(null);
        if (kind == null) {
            if (MISSING.add(id)) {
                SlopCombat.LOGGER.warn("There is no state {}, so nobody gets it", id);
            }
            return 0;
        }
        if (by != null && by != body && !Targets.attackable(by, body)) {
            return 0;
        }
        int ticks = kind.ticks();
        if (ticks < 0 && (!move || by == null)) {
            // Nothing would ever end it.
            return 0;
        }
        UUID giver = kind.perGiver() && by != null ? by.getUUID() : null;
        List<Held> all = BODIES.computeIfAbsent(body, key -> new ArrayList<>());
        Held held = find(all, id, giver);
        if (held == null) {
            held = new Held(id, kind, giver);
            all.add(held);
            if (kind.effect().isPresent()) {
                held.shown = look.begin(body, kind.effect().get());
            }
        }
        held.count = Math.min(kind.most(), held.count + 1);
        held.until = now(body) + ticks;
        held.move = ticks < 0 ? by.getUUID() : null;
        held.weapon = by == body && !kind.stays() ? weapon : null;
        held.blows = kind.blows();
        held.spent = false;
        if (held.shown != null) {
            look.tell(held.shown, held.count, ticks);
        }
        return held.count;
    }

    @Nullable
    private static Held find(List<Held> all, ResourceLocation id, @Nullable UUID giver) {
        for (Held held : all) {
            if (held.id.equals(id) && Objects.equals(held.giver, giver)) {
                return held;
            }
        }
        return null;
    }

    @Nullable
    private static Held find(LivingEntity body, ResourceLocation id, @Nullable ServerPlayer by) {
        List<Held> all = BODIES.isEmpty() ? null : BODIES.get(body);
        if (all == null) {
            return null;
        }
        for (Held held : all) {
            if (held.id.equals(id)
                    && (!held.kind.perGiver()
                            || Objects.equals(held.giver, by == null ? null : by.getUUID()))) {
                return held;
            }
        }
        return null;
    }

    /** How high a state counts on a body, or 0 without it. */
    public static int count(LivingEntity body, ResourceLocation id, @Nullable ServerPlayer by) {
        Held held = find(body, id, by);
        return held == null ? 0 : held.count;
    }

    /** Ends a state and returns how high it counted. */
    public static int take(LivingEntity body, ResourceLocation id, @Nullable ServerPlayer by) {
        Held held = find(body, id, by);
        if (held == null) {
            return 0;
        }
        List<Held> all = BODIES.get(body);
        all.remove(held);
        end(held);
        if (all.isEmpty()) {
            BODIES.remove(body);
        }
        return held.count;
    }

    private static void end(Held held) {
        if (held.shown != null) {
            look.end(held.shown);
            held.shown = null;
        }
    }

    /** An ability's move of this player is over: what lasted as long as it ends. */
    public static void moveOver(UUID player) {
        if (BODIES.isEmpty()) {
            return;
        }
        BODIES.values()
                .removeIf(all -> {
                    all.removeIf(held -> {
                        if (player.equals(held.move)) {
                            end(held);
                            return true;
                        }
                        return false;
                    });
                    return all.isEmpty();
                });
    }

    private static void tick(long now) {
        if (BODIES.isEmpty()) {
            return;
        }
        BODIES.entrySet()
                .removeIf(entry -> {
                    LivingEntity body = entry.getKey();
                    boolean gone = !body.isAlive() || body.isRemoved();
                    ResourceLocation holds =
                            !gone && body instanceof ServerPlayer player
                                    ? AbilityData.kind(player)
                                    : null;
                    entry.getValue()
                            .removeIf(held -> {
                                boolean over =
                                        gone
                                                || held.spent
                                                || held.move == null && now >= held.until
                                                || held.weapon != null
                                                        && !held.weapon.equals(holds);
                                if (over) {
                                    end(held);
                                }
                                return over;
                            });
                    return entry.getValue().isEmpty();
                });
    }

    /** A blow of this body hurt somebody. */
    private static void struck(LivingEntity attacker) {
        List<Held> all = BODIES.isEmpty() ? null : BODIES.get(attacker);
        if (all == null) {
            return;
        }
        // A blade that passes through a crowd is still one blow.
        Object blow = OneBlow.now();
        for (Held held : all) {
            if (held.kind.blows() <= 0 || blow != null && blow.equals(held.blow)) {
                continue;
            }
            held.blow = blow;
            held.blows -= HitShare.of(attacker);
            // It still counts for whom the same blow meets after this one.
            held.spent |= held.blows <= 1.0E-6;
        }
    }

    private static void hurt(LivingEntity body) {
        List<Held> all = BODIES.isEmpty() ? null : BODIES.get(body);
        if (all == null) {
            return;
        }
        for (Held held : List.copyOf(all)) {
            if (held.kind.hurt().isPresent() && !held.spent) {
                ServerPlayer self = body instanceof ServerPlayer player ? player : null;
                give(body, held.kind.hurt().get(), self, held.weapon, false);
            }
        }
    }

    /**
     * What states make of damage, on its way in and before anything else has changed it.
     *
     * @return the damage as it goes on
     */
    public static float scale(LivingEntity victim, DamageSource source, float amount) {
        if (BODIES.isEmpty() || amount <= 0) {
            return amount;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // The void and /kill are nobody's attack and nothing softens them.
            return amount;
        }
        double factor = 1;
        List<Held> own = BODIES.get(victim);
        if (own != null) {
            factor *= factor(victim, own, false);
        }
        if (source.getEntity() instanceof LivingEntity attacker && attacker != victim) {
            List<Held> theirs = BODIES.get(attacker);
            if (theirs != null && attacks(source)) {
                factor *= factor(attacker, theirs, true);
            }
        }
        return (float) (amount * factor);
    }

    /** Its own attacks: blows and what it shot. Not what gear effects, gems or spells do. */
    private static boolean attacks(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                || source.is(DamageTypeTags.IS_PROJECTILE);
    }

    /** States don't multiply: only the one furthest above 1 and the one furthest below count. */
    private static double factor(LivingEntity body, List<Held> all, boolean deals) {
        double up = 1;
        double down = 1;
        boolean boss = false;
        boolean asked = false;
        for (Held held : all) {
            double each = deals ? held.kind.deals() : held.kind.takes();
            if (each == 1) {
                continue;
            }
            if (!asked) {
                asked = true;
                boss = Effects.isBoss(body);
            }
            double factor = (each - 1) * held.count * (boss ? held.kind.boss() : 1) + 1;
            up = Math.max(up, factor);
            down = Math.min(down, Math.max(0, factor));
        }
        return up * down;
    }

    /** What the holder's own attacks do more or less, for tests and the test stand. */
    public static double deals(LivingEntity body) {
        List<Held> all = BODIES.isEmpty() ? null : BODIES.get(body);
        return all == null ? 1 : factor(body, all, true);
    }

    public static double takes(LivingEntity body) {
        List<Held> all = BODIES.isEmpty() ? null : BODIES.get(body);
        return all == null ? 1 : factor(body, all, false);
    }

    /** Whether no hit pushes this body. */
    public static boolean steady(LivingEntity body) {
        return any(body, true);
    }

    /** Whether blows pass through this body, as in a roll. */
    public static boolean untouchable(LivingEntity body) {
        return any(body, false);
    }

    private static boolean any(LivingEntity body, boolean steady) {
        // A player's own game asks from another thread, and its bodies never have one.
        if (BODIES.isEmpty() || body.level().isClientSide()) {
            return false;
        }
        List<Held> all = BODIES.get(body);
        if (all == null) {
            return false;
        }
        for (Held held : all) {
            if (steady ? held.kind.steady() : held.kind.untouchable()) {
                return true;
            }
        }
        return false;
    }
}
