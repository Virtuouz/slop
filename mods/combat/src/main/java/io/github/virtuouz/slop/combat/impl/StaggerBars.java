package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.net.OpenMessage;
import io.github.virtuouz.slop.combat.impl.net.StaggerMessage;
import io.github.virtuouz.slop.combat.mixin.CreeperFuseAccessor;
import io.github.virtuouz.slop.combat.mixin.StunnedGoalsAccessor;
import io.github.virtuouz.slop.combat.mixin.WitherBossAccessor;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The server's stagger bars. A mod's mobs come from the core's {@link Stagger} registry. Vanilla
 * bosses in the tag {@code slop_combat:staggerable} get a bar of the engine's own, and a full one
 * stops them for a moment. Nothing is saved: a bar ends with its mob, when it unloads and with the
 * server.
 */
public final class StaggerBars {
    public static final TagKey<EntityType<?>> STAGGERABLE =
            TagKey.create(
                    Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "staggerable"));

    /** How far the players of a fight see the bar of a mob without a boss bar. */
    private static final double SIGHT = 48;

    private static final Map<Mob, Bar> BARS = new LinkedHashMap<>();

    // Ordinary creatures that a blow interrupted, and the tick in which they may act again.
    private static final Map<Mob, Long> INTERRUPTED = new HashMap<>();

    private static final StaggerTarget VANILLA =
            new StaggerTarget() {
                @Override
                public double capacity(Mob mob) {
                    return busy(mob) ? 0 : CombatConfig.get().stagger().vanillaBar();
                }

                @Override
                public void onFull(Mob mob) {
                    stun(mob);
                }

                @Override
                @Nullable
                public ServerBossEvent bossBar(Mob mob) {
                    return mob instanceof WitherBoss wither
                            ? ((WitherBossAccessor) wither).slop_combat$bossEvent()
                            : null;
                }
            };

    private StaggerBars() {}

    private static final class Bar {
        final Mob mob;
        final StaggerPool pool = new StaggerPool();
        // When each player last hurt the mob, which sizes the bar, and last added to it.
        final Map<UUID, Long> hurt = new HashMap<>();
        final Map<UUID, Long> added = new HashMap<>();
        final Map<UUID, StaggerMessage> sent = new HashMap<>();
        boolean largeTarget;
        int stunTicks;
        int stunLeft;
        // What the mob is doing is called off at the end of the tick, not in the middle of it.
        boolean interrupt;

        Bar(Mob mob) {
            this.mob = mob;
        }
    }

    public static void register() {
        Knockdown.register();
        Stagger.ADDED.register(StaggerBars::add);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) ->
                !(source.getDirectEntity() instanceof Mob mob) || !open(mob));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (!blocked
                    && taken > 0
                    && open(entity)
                    && source.getDirectEntity() instanceof ServerPlayer by) {
                ShieldRules.partner(by)
                        .flatMap(partner -> partner.punish().state())
                        .ifPresent(id -> States.give(entity, id, by, null, false));
            }
            if (entity instanceof Mob mob
                    && source.getEntity() instanceof ServerPlayer player
                    && target(mob) != null) {
                bar(mob).hurt.put(player.getUUID(), now(mob));
            }
        });
        WeakStates.STARTED.register(entity -> {
            Bar bar = entity instanceof Mob mob ? BARS.get(mob) : null;
            if (bar != null) {
                bar.pool.empty();
            }
        });
        WeakStates.register(
                ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "stagger"),
                StaggerBars::stunned);
        ServerTickEvents.END_SERVER_TICK.register(Parts.STAGGER.server(StaggerBars::tick));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                BARS.values().forEach(bar -> bar.sent.remove(handler.player.getUUID())));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            BARS.clear();
            INTERRUPTED.clear();
            OPEN.clear();
            WINDOWS.clear();
            TURNS.clear();
        });
    }

    /** Whether a full bar has stopped this mob. False on a player's game. */
    public static boolean stunned(LivingEntity entity) {
        if (BARS.isEmpty() || entity.level().isClientSide || !(entity instanceof Mob mob)) {
            return false;
        }
        Bar bar = BARS.get(mob);
        return bar != null && bar.mob == mob && bar.stunLeft > 0;
    }

    /**
     * Breaks off what an ordinary creature does, and holds it for a moment, or it would begin its
     * attack anew at once. It is no weak state: it takes no more damage than usual. Returns false
     * for a boss, which only its bar stops.
     */
    public static boolean interrupt(Mob mob, ServerPlayer by) {
        int ticks = (int) Math.round(CombatConfig.get().stagger().interruptSeconds() * 20);
        if (ticks <= 0 || !mob.isAlive() || Harm.isBoss(mob) || target(mob) != null) {
            return false;
        }
        INTERRUPTED.put(mob, now(mob) + ticks);
        // Its melee goal only waits: begun anew, it would strike sooner than it may now.
        breakOff(mob, goal -> !(goal instanceof MeleeAttackGoal));
        // Neither ends with the goal that began it.
        mob.stopUsingItem();
        if (mob instanceof Creeper creeper && !creeper.isIgnited()) {
            creeper.setSwellDir(-1);
        }
        CombatSignals.INTERRUPTED.invoker().onInterrupted(mob, by);
        return true;
    }

    private static final Map<Mob, ShieldRules.Opening> OPEN = new HashMap<>();

    public static boolean open(LivingEntity entity) {
        if (entity.level().isClientSide || !(entity instanceof Mob mob)) return false;
        var window = OPEN.get(mob);
        return window != null && now(mob) < window.until;
    }

    public static boolean anchored(Mob mob) {
        return target(mob) != null
                || Immovable.is(mob)
                || mob.getBbWidth() >= 1.4
                || mob.getBbHeight() >= 2.5;
    }

    /** The caller may still push on a refused repeat. */
    public static boolean expose(Mob mob, ServerPlayer by, boolean bash) {
        if (mob.level().isClientSide || !mob.isAlive() || !ShieldRules.equipped(by)) return false;
        long now = now(mob);
        var window = OPEN.computeIfAbsent(mob, ignored -> new ShieldRules.Opening());
        if (!window.start(now, bash)) return false;
        if (anchored(mob)) {
            if (target(mob) == null && !Immovable.is(mob)) bar(mob).largeTarget = true;
            window.until = now;
            Stagger.add(mob, by, CombatConfig.get().block().perfectStagger());
            return false;
        }
        INTERRUPTED.merge(mob, window.until, Math::max);
        halt(mob, by);
        Engine.stop(mob);
        OpenMessage.send(mob, 30, false);
        return true;
    }

    // Anchor extensions to the original hit so repeated contacts cannot refresh a lock.
    record Window(long start, long end, boolean recovering) {
        static Window contact(
                Window last,
                long now,
                double duration,
                @Nullable Object laps,
                @Nullable Object finish) {
            // The release starts its own full interval, even if a late lap is still active.
            return hit(finish != null && laps == finish ? null : last, now, duration);
        }

        static Window hit(Window last, long now, double duration) {
            boolean active = last != null && now < last.end;
            boolean reduced = active ? last.recovering : last != null && now < last.end + 20;
            long start = active ? last.start : now;
            long end = start + Math.round(duration * (reduced ? .5 : 1));
            return new Window(start, active ? Math.max(end, last.end) : end, reduced);
        }
    }

    private static final Map<Mob, Window> WINDOWS = new HashMap<>();

    // Identity is shared only by the contacts of one spin.
    private static final Map<Mob, Object> TURNS = new HashMap<>();

    public static boolean swept(Mob mob) {
        return TURNS.containsKey(mob) && interrupted(mob);
    }

    static void trip(Mob mob, ServerPlayer by) {
        if (anchored(mob)) {
            expose(mob, by, false);
            return;
        }
        if (swept(mob)) return;
        var now = now(mob);
        WINDOWS.put(mob, new Window(now, now + 20, false));
        OpenMessage.send(mob, 20, true);
        INTERRUPTED.merge(mob, now + 20, Math::max);
        halt(mob, by);
    }

    public static boolean stumble(Mob mob, ServerPlayer by, double ticks) {
        return stumble(mob, by, ticks, null, false);
    }

    public static boolean stumble(
            Mob mob, ServerPlayer by, double ticks, @Nullable Object spin, boolean lap) {
        if (mob.level().isClientSide || !mob.isAlive() || Harm.isBoss(mob) || target(mob) != null)
            return false;
        long now = now(mob);
        double resistance = mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        Window window =
                Window.contact(
                        WINDOWS.get(mob),
                        now,
                        ticks * (1 - resistance),
                        TURNS.get(mob),
                        lap ? null : spin);
        if (window.end <= now) return false;
        WINDOWS.put(mob, window);
        if (lap && spin != null) TURNS.put(mob, spin);
        else TURNS.remove(mob);
        INTERRUPTED.merge(mob, window.end, Math::max);
        halt(mob, by);
        return true;
    }

    static void halt(Mob mob, ServerPlayer by) {
        breakOff(mob, goal -> true);
        mob.stopUsingItem();
        mob.setAggressive(false);
        if (mob instanceof Creeper creeper) {
            creeper.getEntityData().set(CreeperFuseAccessor.slop_combat$ignited(), false);
            ((CreeperFuseAccessor) creeper).slop_combat$swell(0);
            creeper.setSwellDir(-1);
        }
        CombatSignals.INTERRUPTED.invoker().onInterrupted(mob, by);
    }

    /** Whether a blow keeps this creature from acting just now. False on a player's game. */
    public static boolean interrupted(LivingEntity entity) {
        if (INTERRUPTED.isEmpty() || entity.level().isClientSide || !(entity instanceof Mob mob)) {
            return false;
        }
        Long until = INTERRUPTED.get(mob);
        return until != null && now(mob) < until;
    }

    /** A hidden bar and a boss bar use the same point scale. */
    public static double points(LivingEntity body) {
        Bar bar = BARS.get(body);
        return bar == null ? Knockdown.points(body) : bar.pool.points();
    }

    /** The bar as players see it, or empty if the mob has none yet. */
    public static Optional<StaggerMessage> view(Mob mob) {
        Bar bar = BARS.get(mob);
        StaggerTarget target = target(mob);
        return bar == null || target == null
                ? Optional.empty()
                : Optional.of(view(bar, target, target.bossBar(mob)));
    }

    public static boolean usesKnockdown(LivingEntity body) {
        return !(body instanceof Mob mob) || target(mob) == null;
    }

    public static double knockPoints(ResourceLocation family, double specified) {
        if (specified >= 0) return specified;
        return switch (family.getPath()) {
            case "hammer", "cut", "ultra_greatsword" -> 20;
            case "scythe" -> 12;
            case "dagger", "daggers" -> 6;
            case "staff" -> 8;
            case "shield" -> 15;
            default -> 10;
        };
    }

    /** A registered mob's own bar, or else a vanilla boss's. */
    @Nullable
    private static StaggerTarget target(Mob mob) {
        Optional<StaggerTarget> registered = Stagger.target(mob);
        if (registered.isPresent()) {
            return registered.get();
        }
        // The dragon flies on its fight's own phases, which nothing here could stop.
        return mob.getType() != EntityType.ENDER_DRAGON
                        && (mob.getType().is(STAGGERABLE)
                                || BARS.containsKey(mob) && BARS.get(mob).largeTarget)
                ? VANILLA
                : null;
    }

    private static Bar bar(Mob mob) {
        Bar bar = BARS.get(mob);
        if (bar == null || bar.mob != mob) {
            bar = new Bar(mob);
            BARS.put(mob, bar);
        }
        return bar;
    }

    private static void add(Mob mob, ServerPlayer player, double points) {
        if (mob.level().isClientSide
                || !mob.isAlive()
                || !(points > 0)
                || !Double.isFinite(points)) {
            return;
        }
        StaggerTarget target = target(mob);
        if (target == null) {
            Knockdown.add(mob, player.position(), points, player);
            return;
        }
        Bar bar = bar(mob);
        bar.added.put(player.getUUID(), now(mob));
        if (bar.stunLeft > 0 || WeakStates.isExposed(mob)) {
            return;
        }
        double forOne = target.capacity(mob);
        if (bar.pool.add(now(mob), points, size(bar, forOne))) {
            sound(mob, SoundEvents.BELL_RESONATE, 1.2F, 1.4F);
            sound(mob, SoundEvents.ANVIL_LAND, 0.6F, 0.6F);
            // Last, as a weak state started here empties the bar again.
            target.onFull(mob);
        }
    }

    private static double size(Bar bar, double forOne) {
        MinecraftServer server = bar.mob.getServer();
        int players = 0;
        for (UUID id : bar.hurt.keySet()) {
            if (server.getPlayerList().getPlayer(id) != null) {
                players++;
            }
        }
        return CombatConfig.get().stagger().size(forOne, players);
    }

    /** A vanilla boss that can't be staggered now: it isn't fighting yet. */
    private static boolean busy(Mob mob) {
        return mob instanceof WitherBoss wither && wither.getInvulnerableTicks() > 0
                || mob.hasPose(Pose.EMERGING)
                || mob.hasPose(Pose.DIGGING);
    }

    private static void stun(Mob mob) {
        int ticks = (int) Math.round(CombatConfig.get().stagger().stunSeconds() * 20);
        if (ticks <= 0) {
            return;
        }
        Bar bar = bar(mob);
        bar.stunTicks = ticks;
        bar.stunLeft = ticks;
        bar.interrupt = true;
        // Also empties the bar, as for any weak state.
        WeakStates.STARTED.invoker().onChange(mob);
    }

    @SuppressWarnings("unchecked")
    private static void breakOff(Mob mob, Predicate<Goal> which) {
        // Stopping a goal calls off its attack, a guardian's beam for one.
        ((StunnedGoalsAccessor) mob)
                .slop_combat$goals()
                .getAvailableGoals()
                .forEach(goal -> {
                    if (goal.isRunning() && which.test(goal.getGoal())) {
                        goal.stop();
                    }
                });
        ((Brain<LivingEntity>) mob.getBrain()).stopAll((ServerLevel) mob.level(), mob);
        mob.getNavigation().stop();
    }

    private static void interrupt(Mob mob) {
        breakOff(mob, goal -> true);
        // The wither flies at its heads' targets outside of its AI.
        if (mob instanceof WitherBoss wither) {
            for (int head = 0; head < 3; head++) {
                wither.setAlternativeTarget(head, 0);
            }
        }
        mob.setDeltaMovement(mob.getDeltaMovement().multiply(0, 1, 0));
        sound(mob, SoundEvents.SHIELD_BREAK, 1.5F, 0.5F);
    }

    private static void sparks(Mob mob) {
        ((ServerLevel) mob.level())
                .sendParticles(
                        ParticleTypes.CRIT,
                        mob.getX(),
                        mob.getY() + mob.getBbHeight() + 0.2,
                        mob.getZ(),
                        6,
                        mob.getBbWidth() / 3,
                        0.1,
                        mob.getBbWidth() / 3,
                        0.05);
    }

    private static void tick(MinecraftServer server) {
        Knockdown.tick(server.getTickCount());
        OPEN.entrySet()
                .removeIf(e ->
                        e.getKey().isRemoved()
                                || server.getTickCount()
                                        >= Math.max(e.getValue().until, e.getValue().bashUntil));
        OPEN.forEach((mob, window) -> {
            long left = window.until - now(mob);
            if (left > 0 && left % 10 == 0) OpenMessage.send(mob, (int) left, false);
        });
        WINDOWS.entrySet()
                .removeIf(e ->
                        e.getKey().isRemoved() || server.getTickCount() >= e.getValue().end + 20);
        TURNS.keySet().retainAll(WINDOWS.keySet());
        if (!INTERRUPTED.isEmpty()) {
            long tick = server.getTickCount();
            INTERRUPTED.entrySet().removeIf(e -> tick >= e.getValue() || e.getKey().isRemoved());
            INTERRUPTED.forEach((mob, until) -> {
                if (!open(mob) && (until - tick) % 4 == 0) sparks(mob);
            });
        }
        if (BARS.isEmpty()) {
            return;
        }
        StaggerSettings settings = CombatConfig.get().stagger();
        long now = server.getTickCount();
        double memory = settings.playerMemorySeconds() * 20;
        // A copy, as whoever listens to the end of a stun may stagger something.
        for (Bar bar : new ArrayList<>(BARS.values())) {
            Mob mob = bar.mob;
            StaggerTarget target = mob.isRemoved() || !mob.isAlive() ? null : target(mob);
            if (target == null) {
                end(server, bar);
                continue;
            }
            if (bar.stunLeft > 0) {
                stunTick(bar);
            }
            bar.pool.tick(
                    now,
                    settings.fallPerSecond() / 20,
                    settings.fallDelaySeconds() * 20,
                    settings.fullHoldSeconds() * 20);
            bar.hurt.values().removeIf(at -> now - at > memory);
            bar.added.values().removeIf(at -> now - at > memory);
            ServerBossEvent bossBar = target.bossBar(mob);
            if (bossBar == null
                    && bar.hurt.isEmpty()
                    && bar.added.isEmpty()
                    && bar.pool.points() == 0
                    && bar.stunLeft == 0) {
                end(server, bar);
                continue;
            }
            send(server, bar, target, bossBar);
        }
    }

    private static void stunTick(Bar bar) {
        Mob mob = bar.mob;
        if (bar.interrupt) {
            bar.interrupt = false;
            interrupt(mob);
        }
        if (bar.stunLeft % 4 == 0) {
            sparks(mob);
        }
        // The wither moves its own health bar in the AI that is paused.
        if (mob instanceof WitherBoss wither) {
            ((WitherBossAccessor) wither)
                    .slop_combat$bossEvent()
                    .setProgress(wither.getHealth() / wither.getMaxHealth());
        }
        if (--bar.stunLeft == 0) {
            WeakStates.ENDED.invoker().onChange(mob);
        }
    }

    /** Forgets a bar, and takes it off the screens. */
    private static void end(MinecraftServer server, Bar bar) {
        BARS.remove(bar.mob, bar);
        if (bar.stunLeft > 0) {
            bar.stunLeft = 0;
            WeakStates.ENDED.invoker().onChange(bar.mob);
        }
        bar.sent.keySet().forEach(id -> send(server, id, StaggerMessage.gone(bar.mob.getId())));
    }

    private static StaggerMessage view(
            Bar bar, StaggerTarget target, @Nullable ServerBossEvent boss) {
        Mob mob = bar.mob;
        Optional<UUID> under =
                boss != null && boss.isVisible() ? Optional.of(boss.getId()) : Optional.empty();
        double filled = 1;
        StaggerMessage.State state = StaggerMessage.State.FULL;
        if (bar.stunLeft > 0) {
            // Runs out with the stun.
            filled = (double) bar.stunLeft / bar.stunTicks;
        } else if (!bar.pool.full()) {
            double size = size(bar, target.capacity(mob));
            if (size <= 0 || WeakStates.isExposed(mob)) {
                state = StaggerMessage.State.LOCKED;
                filled = 0;
            } else {
                state = StaggerMessage.State.FILLING;
                // Never looks full before it is.
                filled = Math.min(bar.pool.points() / size, 1 - 1.0 / StaggerMessage.STEPS);
            }
        }
        int steps = (int) Math.ceil(filled * StaggerMessage.STEPS);
        return new StaggerMessage(mob.getId(), under, steps, state);
    }

    /** Tells whoever should see the bar, when what they see changes. */
    private static void send(
            MinecraftServer server, Bar bar, StaggerTarget target, @Nullable ServerBossEvent boss) {
        StaggerMessage now = view(bar, target, boss);
        Set<UUID> viewers = new HashSet<>();
        if (now.bossBar().isPresent()) {
            boss.getPlayers().forEach(player -> viewers.add(player.getUUID()));
        } else if (now.filled() > 0) {
            Set<UUID> fighters = new HashSet<>(bar.hurt.keySet());
            fighters.addAll(bar.added.keySet());
            Vec3 at = bar.mob.position();
            for (UUID id : fighters) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null
                        && player.level() == bar.mob.level()
                        && player.position().closerThan(at, SIGHT)) {
                    viewers.add(id);
                }
            }
        }
        List<UUID> left = new ArrayList<>(bar.sent.keySet());
        left.removeAll(viewers);
        for (UUID id : left) {
            bar.sent.remove(id);
            send(server, id, StaggerMessage.gone(bar.mob.getId()));
        }
        for (UUID id : viewers) {
            if (!now.equals(bar.sent.get(id)) && send(server, id, now)) {
                bar.sent.put(id, now);
            }
        }
    }

    private static boolean send(MinecraftServer server, UUID id, StaggerMessage message) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player == null || !ServerPlayNetworking.canSend(player, StaggerMessage.TYPE)) {
            return false;
        }
        ServerPlayNetworking.send(player, message);
        return true;
    }

    private static void sound(Mob mob, SoundEvent sound, float volume, float pitch) {
        mob.level()
                .playSound(
                        null,
                        mob.getX(),
                        mob.getEyeY(),
                        mob.getZ(),
                        sound,
                        SoundSource.HOSTILE,
                        volume,
                        pitch);
    }

    private static long now(Mob mob) {
        return mob.getServer().getTickCount();
    }
}
