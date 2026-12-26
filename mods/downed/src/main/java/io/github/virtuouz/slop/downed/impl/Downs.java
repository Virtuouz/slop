package io.github.virtuouz.slop.downed.impl;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.downed.SlopDowned;
import io.github.virtuouz.slop.downed.api.DownedEvents;
import io.github.virtuouz.slop.downed.api.Way;
import io.github.virtuouz.slop.downed.mixin.LivingEntityInvoker;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Going down, bleeding out, getting up and dying. All on the server. */
public final class Downs {
    /**
     * How long somebody goes on with a way after they last said so. The use key says it every 4.
     */
    public static final int PATIENCE = 10;

    /** Damage that nobody goes down from. Every mod and data pack can add to it. */
    public static final TagKey<DamageType> KILLS_FOR_GOOD =
            TagKey.create(Registries.DAMAGE_TYPE, SlopDowned.id("kills_for_good"));

    /** What gets everyone up when the mod is switched off, or somebody changes to creative. */
    static final ResourceLocation SPARED = SlopDowned.id("spared");

    private static final int SECOND = 20;
    // Beyond the game's own reach, as it allows for the way a message takes.
    private static final double REACH = 6;

    private static final AttachmentType<DownState> STATE =
            AttachmentRegistry.createPersistent(SlopDowned.id("down"), DownState.CODEC);
    private static final AttachmentType<DownState.Before> BEFORE =
            AttachmentRegistry.createPersistent(
                    SlopDowned.id("down_before"), DownState.Before.CODEC);

    // What the death message says of those who died down. The entity is gone once they respawn.
    private static final Map<LivingEntity, Component> LAST_WORDS = new WeakHashMap<>();

    private Downs() {}

    public static void register() {
        Downed.when(Downs::isDown);
        // Whatever else keeps somebody alive comes first.
        ResourceLocation last = SlopDowned.id("last");
        ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(Event.DEFAULT_PHASE, last);
        ServerLivingEntityEvents.ALLOW_DEATH.register(
                last,
                (entity, source, amount) ->
                        !(entity instanceof ServerPlayer player) || dies(player, source));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (taken > 0 && entity instanceof ServerPlayer player) {
                hit(player);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(Messages.PERF.server(Downs::tick));
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> joined(handler.player));
        EntityTrackingEvents.START_TRACKING.register((entity, viewer) -> {
            if (entity instanceof ServerPlayer player && state(player) != null) {
                Messages.send(viewer, message(player));
            }
        });
        EntityTrackingEvents.STOP_TRACKING.register((entity, viewer) -> {
            if (entity instanceof ServerPlayer player && state(player) != null) {
                Messages.send(viewer, Messages.State.up(player.getUUID()));
            }
        });
    }

    private static boolean isDown(Player player) {
        return player instanceof ServerPlayer server
                ? state(server) != null
                : player.level().isClientSide && SeenDown.all().containsKey(player.getUUID());
    }

    @Nullable
    private static DownState state(ServerPlayer player) {
        return player.getAttached(STATE);
    }

    private static long time(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    // ---- Going down

    /** They have no health left. Whether they die of it. */
    private static boolean dies(ServerPlayer player, DamageSource source) {
        if (state(player) != null || !goesDown(player, source)) {
            return true;
        }
        // The game would only ask for a totem now. If they have one it has already helped.
        if (((LivingEntityInvoker) player).slopDowned$totem(source)) {
            return false;
        }
        down(player, source);
        return false;
    }

    private static boolean goesDown(ServerPlayer player, DamageSource source) {
        return SlopDowned.CONFIG.get().enabled()
                && !source.is(KILLS_FOR_GOOD)
                && !player.isCreative()
                && !player.isSpectator()
                && !(player instanceof FakePlayer)
                && !Downed.isDeadly(player, source)
                && DownedEvents.ALLOW_DOWN.invoker().allow(player, source);
    }

    static void down(ServerPlayer player, DamageSource source) {
        DownedConfig config = SlopDowned.CONFIG.get();
        // Before anything is let go of: it names what they were doing.
        Cause cause = Cause.of(player, source);
        letGoOfEverything(player);
        long now = time(player.server);
        DownState.Before before = player.getAttached(BEFORE);
        int times =
                before != null && now - before.at() < config.againMinutes() * 60 * SECOND
                        ? before.times() + 1
                        : 0;
        player.setAttached(BEFORE, new DownState.Before(now, times));
        double bleeds =
                config.downedHealth()
                        / config.bleedSeconds()
                        * Math.pow(config.againFactor(), Math.min(times, 30));
        float health = (float) config.downedHealth();
        player.setAttached(STATE, new DownState(cause, bleeds, health, now));
        player.setAbsorptionAmount(0);
        Pins.hold(player, config);
        player.setHealth(health);
        player.setPose(Pose.SWIMMING);
        Messages.show(player, message(player));
        Tells.down(player);
        DownedEvents.DOWN.invoker().down(player, source);
    }

    private static void letGoOfEverything(ServerPlayer player) {
        player.closeContainer();
        player.stopUsingItem();
        if (player.isSleeping()) {
            player.stopSleepInBed(true, true);
        }
        player.stopRiding();
        player.stopFallFlying();
        player.setSprinting(false);
        if (player.fishing != null) {
            player.fishing.discard();
        }
    }

    // ---- While they are down

    private static void tick(MinecraftServer server) {
        // A copy: a death may make a player leave.
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            DownState state = state(player);
            if (state != null) {
                tick(player, state);
            }
        }
    }

    /** For tests, which can't wait for the server's next look. */
    public static void tick(ServerPlayer player) {
        DownState state = state(player);
        if (state != null) {
            tick(player, state);
        }
    }

    private static void tick(ServerPlayer player, DownState state) {
        DownedConfig config = SlopDowned.CONFIG.get();
        if (!player.isAlive()) {
            // Something took their health without a blow.
            die(player, state);
            return;
        }
        if (!config.enabled() || player.isCreative() || player.isSpectator()) {
            up(player, SPARED, player, (float) config.risenHealthPercent() / 100);
            return;
        }
        Pins.hold(player, config);
        if (player.isSprinting()) {
            player.setSprinting(false);
        }
        goUp(player, state);
        if (state(player) != state) {
            return;
        }
        bleed(player, state);
        if (state(player) != state) {
            return;
        }
        state.health = player.getHealth();
        if (player.tickCount % SECOND == 0) {
            MobTargets.turnFrom(player);
        }
    }

    /**
     * Once a second, as each time is a message to every player around. If they were away it is all
     * of that time at once.
     */
    private static void bleed(ServerPlayer player, DownState state) {
        if (state.now != null && state.now.helpedUntil >= 0) {
            return;
        }
        long now = time(player.server);
        long ago = now - state.bled;
        if (ago >= 0 && ago < SECOND) {
            return;
        }
        state.bled = now;
        double health = player.getHealth() - state.bleeds * Math.max(0, ago) / SECOND;
        // What many small steps leave over is no life.
        if (health < 0.005) {
            die(player, state);
            return;
        }
        player.setHealth((float) health);
        Messages.show(player, message(player));
        Tells.left(player, secondsLeft(player));
    }

    private static void joined(ServerPlayer player) {
        DownState state = state(player);
        if (state == null || !player.isAlive()) {
            return;
        }
        // The game cut it down to what a player usually has.
        Pins.hold(player, SlopDowned.CONFIG.get());
        player.setHealth(state.health);
        player.setPose(Pose.SWIMMING);
        Messages.send(player, message(player));
        Tells.down(player);
    }

    private static Messages.State message(ServerPlayer player) {
        DownState state = Objects.requireNonNull(state(player));
        double whole = SlopDowned.CONFIG.get().downedHealth() / state.bleeds;
        DownState.Try now = state.now;
        if (now == null) {
            return new Messages.State(
                    player.getUUID(), (float) secondsLeft(player), (float) whole, 0, 0, List.of());
        }
        List<String> helpers =
                now.helpers.keySet().stream()
                        .filter(id -> !id.equals(player.getUUID()))
                        .map(id -> player.server.getPlayerList().getPlayer(id))
                        .filter(Objects::nonNull)
                        .map(ServerPlayer::getScoreboardName)
                        .toList();
        return new Messages.State(
                player.getUUID(),
                (float) secondsLeft(player),
                (float) whole,
                (float) now.ticks / now.whole,
                (float) now.whole / SECOND,
                helpers);
    }

    public static double secondsLeft(ServerPlayer player) {
        DownState state = state(player);
        if (state == null) {
            return 0;
        }
        boolean paused = state.now != null && state.now.helpedUntil >= 0;
        long until = paused ? state.now.helpedUntil : time(player.server);
        double since = Math.max(0, until - state.bled) / (double) SECOND;
        return Math.max(0, player.getHealth() / state.bleeds - since);
    }

    // ---- Getting up

    /** Another player holds the use key on somebody. */
    static boolean help(ServerPlayer player, ServerPlayer helper, ItemStack with) {
        ResourceLocation way = Ways.by(WayFiles.How.HELP, with).orElse(Ways.HAND);
        return goOn(player, way, helper, with);
    }

    public static boolean goOn(
            ServerPlayer player, ResourceLocation id, ServerPlayer helper, ItemStack with) {
        DownState state = state(player);
        Way way = Ways.get(id).orElse(null);
        Way.Attempt attempt = new Way.Attempt(player, helper, with);
        if (state == null || way == null || !near(attempt) || !way.possible(attempt)) {
            return false;
        }
        int whole = way.ticks(attempt);
        if (whole <= 0) {
            return done(state, id, way, attempt);
        }
        if (state.now != null && !state.now.way.equals(id)) {
            // One thing at a time.
            return false;
        }
        boolean began = state.now == null;
        if (began) {
            state.now = new DownState.Try(id);
        }
        state.now.whole = whole;
        if (!attempt.alone()) {
            pause(state, time(player.server));
        }
        state.now.with.put(helper.getUUID(), with);
        boolean joined =
                state.now.helpers.put(helper.getUUID(), player.server.getTickCount()) == null;
        if (began || joined) {
            Messages.show(player, message(player));
        }
        return true;
    }

    /** Somebody else goes on helping: the time since they last said so was no bleeding. */
    private static void pause(DownState state, long now) {
        if (state.now.helpedUntil >= 0) {
            state.bled += now - state.now.helpedUntil;
        }
        state.now.helpedUntil = now;
    }

    private static boolean near(Way.Attempt attempt) {
        ServerPlayer helper = attempt.helper();
        return attempt.alone()
                || helper.isAlive()
                        && !helper.isSpectator()
                        && !helper.hasDisconnected()
                        && !Held.is(helper)
                        && helper.level() == attempt.down().level()
                        && helper.distanceToSqr(attempt.down()) <= REACH * REACH;
    }

    private static void goUp(ServerPlayer player, DownState state) {
        DownState.Try now = state.now;
        if (now == null) {
            return;
        }
        Way way = Ways.get(now.way).orElse(null);
        int tick = player.server.getTickCount();
        Way.Attempt first = null;
        int before = now.helpers.size();
        for (var entry : List.copyOf(now.helpers.entrySet())) {
            ServerPlayer helper = player.server.getPlayerList().getPlayer(entry.getKey());
            Way.Attempt attempt =
                    helper == null
                            ? null
                            : new Way.Attempt(player, helper, now.with.get(entry.getKey()));
            if (way == null
                    || attempt == null
                    || tick - entry.getValue() > PATIENCE
                    || !near(attempt)
                    || !way.possible(attempt)) {
                now.helpers.remove(entry.getKey());
                now.with.remove(entry.getKey());
            } else if (first == null) {
                first = attempt;
            }
        }
        if (first == null) {
            breakOff(player);
            return;
        }
        if (now.helpers.size() == 1 && now.helpers.containsKey(player.getUUID())) {
            now.helpedUntil = -1;
        }
        if (now.helpers.size() != before) {
            Messages.show(player, message(player));
        }
        now.ticks++;
        if (now.ticks >= now.whole) {
            if (!done(state, now.way, way, first)) {
                breakOff(player);
            }
        } else if (now.ticks % 5 == 0) {
            Tells.helping(player, now, first.helper());
        }
    }

    private static boolean done(
            DownState state, ResourceLocation id, Way way, Way.Attempt attempt) {
        ServerPlayer player = attempt.down();
        // Nobody pays for what somebody else then forbids.
        if (!mayGetUp(player, id, attempt.helper())) {
            return false;
        }
        float health = way.health(attempt);
        if (!way.pay(attempt) || state(player) != state) {
            return false;
        }
        up(player, id, attempt.helper(), health);
        return true;
    }

    public static boolean rise(
            ServerPlayer player, ResourceLocation cause, ServerPlayer helper, float health) {
        if (state(player) == null || !player.isAlive() || !mayGetUp(player, cause, helper)) {
            return false;
        }
        up(player, cause, helper, health);
        return true;
    }

    private static boolean mayGetUp(
            ServerPlayer player, ResourceLocation cause, ServerPlayer helper) {
        return DownedEvents.ALLOW_UP.invoker().allow(player, cause, helper);
    }

    private static void up(
            ServerPlayer player, ResourceLocation cause, ServerPlayer helper, float health) {
        end(player);
        player.setHealth(Math.max(1, player.getMaxHealth() * Math.clamp(health, 0, 1)));
        Tells.up(player);
        DownedEvents.UP.invoker().up(player, cause, helper);
    }

    public static void breakOff(ServerPlayer player) {
        DownState state = state(player);
        if (state != null && state.now != null) {
            state.now = null;
            Messages.show(player, message(player));
        }
    }

    /** Somebody lost health: whoever they help or are helped by has to begin again. */
    private static void hit(ServerPlayer hit) {
        DownState own = state(hit);
        if (own != null) {
            // They may leave in this very tick.
            own.health = hit.getHealth();
            Messages.show(hit, message(hit));
        }
        for (ServerPlayer player : hit.server.getPlayerList().getPlayers()) {
            DownState state = state(player);
            if (state != null
                    && state.now != null
                    && (player == hit || state.now.helpers.containsKey(hit.getUUID()))
                    && Ways.get(state.now.way).map(Way::brokenByHits).orElse(true)) {
                breakOff(player);
            }
        }
    }

    // ---- Dying

    public static void giveUp(ServerPlayer player) {
        DownState state = state(player);
        if (state != null && player.isAlive()) {
            die(player, state);
        }
    }

    private static void die(ServerPlayer player, DownState state) {
        player.setHealth(0);
        player.makeSound(SoundEvents.PLAYER_DEATH);
        player.die(state.cause.source(player));
    }

    /**
     * From the mixin, as somebody dies: what they die of. Whoever is down dies of what brought them
     * down, whatever finished them, unless it would have killed anybody.
     */
    public static DamageSource dying(ServerPlayer player, DamageSource source) {
        DownState state = state(player);
        if (state == null) {
            return source;
        }
        end(player);
        player.removeAttached(BEFORE);
        boolean own = source.is(KILLS_FOR_GOOD) || Downed.isDeadly(player, source);
        if (!own || source.getEntity() == null) {
            state.cause.credit(player);
        }
        if (own) {
            return source;
        }
        LAST_WORDS.put(player, state.cause.message());
        return state.cause.source(player);
    }

    /** From the mixin: what the death message says instead, or null. */
    @Nullable
    public static Component lastWords(LivingEntity dead) {
        return LAST_WORDS.isEmpty() || dead.isAlive() ? null : LAST_WORDS.get(dead);
    }

    /** They are no longer down, however that came. */
    private static void end(ServerPlayer player) {
        player.removeAttached(STATE);
        Pins.letGo(player);
        Messages.show(player, Messages.State.up(player.getUUID()));
    }
}
