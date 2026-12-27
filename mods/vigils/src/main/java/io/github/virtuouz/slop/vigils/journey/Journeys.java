package io.github.virtuouz.slop.vigils.journey;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.InCombat;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.journey.JourneyMessage.Stage;
import io.github.virtuouz.slop.vigils.net.Messages;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Counts the time of every {@link Trip}. Whoever is on one stands rooted to the ground. A hit sets
 * them back; sneaking, attacking, using something and rolling break it off, and so does everything
 * that takes them from where they stand. Nothing of it is saved: whoever leaves the game in the
 * middle is still where they were.
 */
public final class Journeys {
    // How often a trip is asked whether something is in its way, in ticks.
    private static final int ASK_EVERY = 5;
    // Whoever comes into sight this long after an arrival still sees the end of it.
    private static final int ARRIVING = 50;

    private static final ResourceLocation ROOTED = SlopVigils.id("rooted");
    private static final List<Holder<Attribute>> LEGS =
            List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH);
    private static final Perf.Part PERF = Perf.part(SlopVigils.MOD_ID, "journeys");

    /** Until when a player rests, in the time of the world, which stands still with the server. */
    private static final AttachmentType<Long> RESTS_UNTIL =
            AttachmentRegistry.create(
                    SlopVigils.id("rests_until"),
                    builder -> builder.persistent(Codec.LONG).copyOnDeath());

    private static final Map<UUID, Journey> RUNNING = new LinkedHashMap<>();
    private static final Map<UUID, Arrival> ARRIVED = new HashMap<>();

    private static final class Journey {
        final ServerPlayer player;
        final Trip trip;
        final ServerLevel level;
        final Vec3 start;
        double done;
        boolean fighting;
        // Sneaking breaks it off, but not if the key was down from the start.
        boolean stood;
        int ticks;
        int waited;

        Journey(ServerPlayer player, Trip trip) {
            this.player = player;
            this.trip = trip;
            level = player.serverLevel();
            start = player.position();
        }

        double perTick() {
            return 1 / Math.max(1, trip.seconds(fighting) * 20);
        }
    }

    private record Arrival(JourneyMessage message, int tick) {}

    private Journeys() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(
                PERF.server(server -> {
                    for (Journey journey : List.copyOf(RUNNING.values())) {
                        // One of them may have ended by the end of another.
                        if (RUNNING.get(journey.player.getUUID()) == journey) {
                            tick(journey);
                        }
                    }
                    ARRIVED.values().removeIf(came -> server.getTickCount() - came.tick > ARRIVING);
                }));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (victim instanceof ServerPlayer player && taken > 0 && !blocked) {
                hit(player, source);
            }
        });
        // Before the player is saved.
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            stop(handler.player, null);
            ARRIVED.remove(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            RUNNING.clear();
            ARRIVED.clear();
        });
        EntityTrackingEvents.START_TRACKING.register((entity, viewer) -> {
            if (entity instanceof ServerPlayer player) {
                show(player, viewer);
            }
        });
        letGo();
    }

    /** Whatever a hand does ends it. */
    private static void letGo() {
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> acts(player));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> acts(player));
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> acts(player));
        UseItemCallback.EVENT.register((player, level, hand) -> {
            acts(player);
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        });
        // The key that began it at the fire may still be held.
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                level.getBlockState(hit.getBlockPos()).is(Vigil.BLOCK)
                        ? InteractionResult.PASS
                        : acts(player));
        CombatSignals.SWING.register((player, heavy) -> acts(player));
        CombatSignals.ROLL.register((player, start, direction) -> acts(player));
    }

    private static InteractionResult acts(Player player) {
        if (player instanceof ServerPlayer one) {
            stop(one, why("let_go"));
        }
        return InteractionResult.PASS;
    }

    // Asked by others

    public static boolean isOn(ServerPlayer player) {
        return RUNNING.containsKey(player.getUUID());
    }

    /** How far they are, from 0 to 1. */
    public static double done(ServerPlayer player) {
        Journey journey = RUNNING.get(player.getUUID());
        return journey == null ? 0 : journey.done;
    }

    /** How long they have to rest until the next journey, in ticks. */
    public static long rest(ServerPlayer player) {
        // More than the whole can only come from settings that changed.
        long whole = Math.round(SlopVigils.CONFIG.get().restMinutes() * 1200);
        long left = player.getAttachedOrElse(RESTS_UNTIL, 0L) - now(player);
        return Math.clamp(left, 0, whole);
    }

    public static void setRest(ServerPlayer player, long ticks) {
        if (ticks <= 0) {
            player.removeAttached(RESTS_UNTIL);
        } else {
            player.setAttached(RESTS_UNTIL, now(player) + ticks);
        }
    }

    private static long now(ServerPlayer player) {
        return player.server.overworld().getGameTime();
    }

    // Beginning and end

    /** Begins it, or says why not. */
    public static Optional<Component> start(ServerPlayer player, Trip trip) {
        if (isOn(player)) {
            return Optional.of(why("already"));
        }
        Optional<Component> hindrance = body(player).or(() -> trip.hindrance(player));
        if (hindrance.isEmpty() && !player.onGround()) {
            hindrance = Optional.of(why("no_ground"));
        }
        if (hindrance.isPresent()) {
            return hindrance;
        }
        player.closeContainer();
        player.stopUsingItem();
        Journey journey = new Journey(player, trip);
        journey.fighting = isFighting(player);
        RUNNING.put(player.getUUID(), journey);
        ARRIVED.remove(player.getUUID());
        root(player, true);
        trip.begin(player);
        tell(journey, Stage.GOES);
        return Optional.empty();
    }

    /** Breaks off what the player is on, if anything. The reason is for them to read. */
    public static void stop(ServerPlayer player, @Nullable Component why) {
        Journey journey = RUNNING.get(player.getUUID());
        if (journey != null) {
            leave(journey);
            tell(journey, Stage.STOPPED);
            sound(journey, SoundEvents.STONE_BREAK, 0.8F, 0.7F);
            if (why != null) {
                Messages.tell(player, why);
            }
        }
    }

    private static void leave(Journey journey) {
        RUNNING.remove(journey.player.getUUID(), journey);
        root(journey.player, false);
        journey.trip.close(journey.player);
    }

    private static void root(ServerPlayer player, boolean rooted) {
        for (Holder<Attribute> attribute : LEGS) {
            root(player, attribute, rooted, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
        // Else a few blows would push them away, though a blow only costs time.
        root(
                player,
                Attributes.KNOCKBACK_RESISTANCE,
                rooted,
                1,
                AttributeModifier.Operation.ADD_VALUE);
        if (rooted) {
            player.setSprinting(false);
        }
    }

    private static void root(
            ServerPlayer player,
            Holder<Attribute> attribute,
            boolean rooted,
            double by,
            AttributeModifier.Operation how) {
        var value = player.getAttribute(attribute);
        if (value != null) {
            value.removeModifier(ROOTED);
            if (rooted) {
                value.addTransientModifier(new AttributeModifier(ROOTED, by, how));
            }
        }
    }

    // Meanwhile

    private static void tick(Journey journey) {
        ServerPlayer player = journey.player;
        journey.ticks++;
        Optional<Component> hindrance = body(player).or(() -> moved(journey));
        if (hindrance.isEmpty() && journey.ticks % ASK_EVERY == 0) {
            hindrance = journey.trip.hindrance(player);
        }
        if (hindrance.isPresent()) {
            stop(player, hindrance.get());
            return;
        }
        boolean fighting = isFighting(player);
        if (fighting != journey.fighting) {
            journey.fighting = fighting;
            tell(journey, Stage.GOES);
        }
        double before = journey.done;
        double next = before + journey.perTick();
        // Nobody stands blind and waits: the view closes in the last second only once all is ready.
        double last = Math.max(0, 1 - 20 * journey.perTick());
        if (next > last && !journey.trip.isReady(player)) {
            if (++journey.waited > SlopVigils.CONFIG.get().landSeconds() * 20) {
                stop(player, why("no_land"));
                return;
            }
            journey.done = Math.min(next, Math.max(last, before));
            if (journey.waited == 1) {
                tell(journey, Stage.GOES);
            }
            return;
        }
        if (journey.waited > 0) {
            journey.waited = 0;
            tell(journey, Stage.GOES);
        }
        journey.done = next;
        if (journey.ticks % 20 == 0 && journey.trip.leads()) {
            sound(
                    journey,
                    SoundEvents.POINTED_DRIPSTONE_LAND,
                    0.35F,
                    0.5F + 0.3F * (float) journey.done);
        }
        if (journey.done >= 1) {
            end(journey);
        }
    }

    private static void end(Journey journey) {
        ServerPlayer player = journey.player;
        Optional<Component> hindrance = journey.trip.hindrance(player);
        if (hindrance.isPresent()) {
            stop(player, hindrance.get());
            return;
        }
        List<ServerPlayer> watching = watching(player);
        JourneyMessage gone = message(journey, journey.trip.leads() ? Stage.LEFT : Stage.DONE);
        Vec3 from = player.position();
        ServerLevel level = player.serverLevel();
        Optional<Component> failure = journey.trip.end(player);
        if (failure.isPresent()) {
            stop(player, failure.get());
            return;
        }
        leave(journey);
        watching.forEach(viewer -> Messages.send(viewer, gone));
        if (!journey.trip.leads()) {
            return;
        }
        level.playSound(
                null,
                from.x,
                from.y,
                from.z,
                SoundEvents.FIRE_EXTINGUISH,
                SoundSource.PLAYERS,
                0.6F,
                0.6F);
        JourneyMessage came =
                new JourneyMessage(
                        player.getUUID(),
                        journey.trip.picture(),
                        Stage.CAME,
                        0,
                        0,
                        false,
                        player.position(),
                        journey.trip.source(player));
        ARRIVED.put(player.getUUID(), new Arrival(came, player.server.getTickCount()));
        watching(player).forEach(viewer -> Messages.send(viewer, came));
        player.serverLevel()
                .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        SoundEvents.FIRECHARGE_USE,
                        SoundSource.PLAYERS,
                        0.4F,
                        0.6F);
    }

    /** Damage that somebody or something thrown did. Burning and falling take nothing back. */
    private static void hit(ServerPlayer player, DamageSource source) {
        Journey journey = RUNNING.get(player.getUUID());
        if (journey == null || source.getDirectEntity() == null && source.getEntity() == null) {
            return;
        }
        // This very blow may have begun the fight.
        journey.fighting = isFighting(player);
        double back = SlopVigils.CONFIG.get().hitSetbackSeconds() * 20 * journey.perTick();
        journey.done = Math.max(0, journey.done - back);
        tell(journey, Stage.HIT);
        sound(journey, SoundEvents.DEEPSLATE_BREAK, 1, 0.7F);
    }

    private static boolean isFighting(ServerPlayer player) {
        int ticks = (int) Math.round(SlopVigils.CONFIG.get().combatSeconds() * 20);
        return ticks > 0 && InCombat.within(player, ticks);
    }

    /** What keeps anybody from any of it. */
    private static Optional<Component> body(ServerPlayer player) {
        if (!player.isAlive() || player.isRemoved() || player.isSpectator()) {
            return Optional.of(why("not_alive"));
        }
        if (Held.is(player)) {
            return Optional.of(why("held"));
        }
        if (player.isPassenger()) {
            return Optional.of(why("riding"));
        }
        if (player.isSleeping()) {
            return Optional.of(why("asleep"));
        }
        return player.isFallFlying() ? Optional.of(why("no_ground")) : Optional.empty();
    }

    private static Optional<Component> moved(Journey journey) {
        ServerPlayer player = journey.player;
        double within = SlopVigils.CONFIG.get().stayWithin();
        if (player.level() != journey.level
                || player.position().distanceToSqr(journey.start) > within * within) {
            return Optional.of(why("driven_away"));
        }
        if (!player.isShiftKeyDown()) {
            journey.stood = true;
        } else if (journey.stood) {
            return Optional.of(why("let_go"));
        }
        return Optional.empty();
    }

    // What others hear of it

    private static Component why(String key) {
        return Component.translatable("slop_vigils.why." + key);
    }

    private static void sound(Journey journey, SoundEvent sound, float volume, float pitch) {
        ServerPlayer player = journey.player;
        player.serverLevel()
                .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        sound,
                        SoundSource.PLAYERS,
                        volume,
                        pitch);
    }

    private static JourneyMessage message(Journey journey, Stage stage) {
        return new JourneyMessage(
                journey.player.getUUID(),
                journey.trip.picture(),
                stage,
                (float) journey.done,
                journey.waited > 0 ? 0 : (float) journey.perTick(),
                journey.fighting,
                journey.player.position(),
                journey.trip.focus());
    }

    private static void tell(Journey journey, Stage stage) {
        JourneyMessage message = message(journey, stage);
        watching(journey.player).forEach(viewer -> Messages.send(viewer, message));
    }

    /** The player and everyone who sees them. */
    private static List<ServerPlayer> watching(ServerPlayer player) {
        var all = new LinkedHashSet<>(PlayerLookup.tracking(player));
        all.add(player);
        return List.copyOf(all);
    }

    private static void show(ServerPlayer player, ServerPlayer viewer) {
        Journey journey = RUNNING.get(player.getUUID());
        if (journey != null) {
            Messages.send(viewer, message(journey, Stage.GOES));
            return;
        }
        Arrival came = ARRIVED.get(player.getUUID());
        if (came != null && player.server.getTickCount() - came.tick <= ARRIVING) {
            Messages.send(viewer, came.message);
        }
    }
}
