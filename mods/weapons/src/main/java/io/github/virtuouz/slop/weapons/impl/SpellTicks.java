package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.effect.Foes;
import io.github.virtuouz.slop.weapons.impl.SpellActions.AfterPause;
import io.github.virtuouz.slop.weapons.impl.SpellActions.LateFire;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** What outlasts the hit. Changing hands can't take back a spell or shorten a pause. */
final class SpellTicks {
    private static final List<Echo> ECHOES = new ArrayList<>();
    private static final List<Rune> RUNES = new ArrayList<>();
    private static final Map<ServerPlayer, Integer> LAST_HIT = new WeakHashMap<>();

    private SpellTicks() {}

    static void register() {
        // Feed existing runes before the heavy hit can plant a new one.
        var feed = SpellActions.id("feed");
        CombatSignals.HIT.addPhaseOrdering(feed, Event.DEFAULT_PHASE);
        CombatSignals.HIT.register(
                feed,
                (attacker, target, damage, heavy, swing) -> {
                    for (Rune rune : RUNES) {
                        if (rune.hit.owner == attacker
                                && rune.hit.target == target
                                && damage > 0
                                && rune.hit.left() > 0) {
                            rune.fed += damage;
                            rune.hits += HitShare.of(attacker);
                        }
                    }
                });
        var remember = SpellActions.id("remember_hit");
        CombatSignals.HIT.addPhaseOrdering(Event.DEFAULT_PHASE, remember);
        CombatSignals.HIT.register(
                remember,
                (attacker, target, damage, heavy, swing) -> {
                    if (attacker instanceof ServerPlayer player && damage > 0) {
                        LAST_HIT.put(player, player.server.getTickCount());
                    }
                });
        ServerTickEvents.END_SERVER_TICK.register(SpellTicks::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ECHOES.clear();
            RUNES.clear();
            LAST_HIT.clear();
        });
    }

    private static int idle(ServerPlayer player) {
        // Arrows already recorded this victim. Use the previous hit from the signal.
        int since =
                CombatSignals.isActive()
                                || Volley.weapon(player).isPresent()
                                || player.getLastHurtMobTimestamp() == 0
                        ? Integer.MAX_VALUE
                        : player.tickCount - player.getLastHurtMobTimestamp();
        Integer last = LAST_HIT.get(player);
        return last == null ? since : Math.min(since, player.server.getTickCount() - last);
    }

    static boolean afterPause(ServerPlayer player, double seconds) {
        boolean ready = idle(player) >= Math.round(seconds * 20);
        LAST_HIT.put(player, player.server.getTickCount());
        return ready;
    }

    static void echo(ServerPlayer player, LivingEntity target, double seconds, float damage) {
        SpellRelease.send(
                SpellRelease.Kind.ECHO,
                player,
                target,
                (int) Math.round(seconds * 20),
                0,
                0,
                List.of());
        ECHOES.add(new Echo(new Hit(player, target, seconds), damage));
    }

    static void plant(ServerPlayer player, LivingEntity target, float heavy, LateFire fire) {
        RUNES.add(new Rune(new Hit(player, target, fire.seconds()), heavy, fire));
    }

    private record Hit(ServerPlayer owner, LivingEntity target, ServerLevel level, long due) {
        Hit(ServerPlayer owner, LivingEntity target, double seconds) {
            this(
                    owner,
                    target,
                    owner.serverLevel(),
                    owner.server.getTickCount() + Math.round(seconds * 20));
        }

        long left() {
            return due - owner.server.getTickCount();
        }

        boolean gone() {
            return !owner.isAlive()
                    || owner.gameMode.getGameModeForPlayer() == GameType.SPECTATOR
                    || !target.isAlive()
                    || owner.level() != level
                    || target.level() != level
                    || !Effects.mayHarm(owner, target);
        }
    }

    private record Echo(Hit hit, float damage) {
        boolean finished() {
            if (hit.gone()) {
                return true;
            }
            if (hit.left() > 0) {
                return false;
            }
            Effects.damage(hit.owner, hit.target, damage);
            return true;
        }
    }

    private static final class Rune {
        private final Hit hit;
        private final float heavy;
        private final LateFire fire;
        private double fed;
        // In whole swings, so that many small blows don't light it sooner.
        private double hits;

        private Rune(Hit hit, float heavy, LateFire fire) {
            this.hit = hit;
            this.heavy = heavy;
            this.fire = fire;
        }

        private boolean finished() {
            if (hit.gone()) {
                return true;
            }
            if (hit.left() > 0) {
                if (hit.left() % 2 == 0) {
                    SpellShapes.rune(hit.owner, hit.target, (int) Math.ceil(hits - 1e-6));
                }
                return false;
            }
            Vec3 at = hit.target.getBoundingBox().getCenter();
            List<Vec3> struck = new ArrayList<>();
            float damage = (float) Math.min(fed * fire.fraction(), heavy * fire.cap());
            if (damage > 0) {
                Effects.damage(hit.owner, hit.target, damage);
                for (LivingEntity other :
                        Foes.near(hit.owner, hit.level, at, fire.radius(), Optional.empty())) {
                    if (other != hit.target) {
                        float before = other.getHealth() + other.getAbsorptionAmount();
                        Effects.damage(hit.owner, other, (float) (damage * fire.splash()));
                        if (struck.size() < 12
                                && other.getHealth() + other.getAbsorptionAmount() < before) {
                            struck.add(other.getBoundingBox().getCenter());
                        }
                    }
                }
            }
            SpellRelease.send(
                    SpellRelease.Kind.FIRE,
                    hit.owner,
                    hit.target,
                    9,
                    fire.radius(),
                    fire.cap() > 0 ? damage / (heavy * fire.cap()) : 0,
                    struck);
            return true;
        }
    }

    private static void tick(MinecraftServer server) {
        ECHOES.removeIf(Echo::finished);
        RUNES.removeIf(Rune::finished);
        if (server.getTickCount() % 2 == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.isAlive() && !player.isSpectator() && !Downed.is(player)) {
                    charge(player, player.getMainHandItem(), false);
                    if (DualWield.paired(player)) {
                        charge(player, player.getOffhandItem(), true);
                    }
                }
            }
        }
    }

    private static void charge(ServerPlayer player, ItemStack stack, boolean offhand) {
        LesserSpells.of(player.registryAccess(), stack)
                .filter(spell -> spell.asleep().isEmpty())
                .flatMap(spell -> spell.data())
                .ifPresent(data -> {
                    for (var condition : data.conditions()) {
                        if (condition instanceof AfterPause pause) {
                            double fraction = idle(player) / (pause.seconds() * 20);
                            SpellShapes.charge(player, offhand, Math.min(1, fraction));
                        }
                    }
                });
    }
}
