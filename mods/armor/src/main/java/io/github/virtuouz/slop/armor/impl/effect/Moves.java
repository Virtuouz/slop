package io.github.virtuouz.slop.armor.impl.effect;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * How players in rolled armor stand, sneak, run and land, which sets their effects off, and what
 * those effects do to the player for a while. Nothing of it is saved.
 */
public final class Moves {
    /** How often something that lasts is set off again. */
    private static final int INTERVAL = 10;

    // What is set off again in time never runs out in between.
    private static final int LASTS = INTERVAL + 2;

    // Less than this in a tick is standing, squared.
    private static final double STEP = 1e-4;
    private static final ResourceLocation ROOTED = SlopArmor.id("rooted");
    private static final ResourceLocation QUICKENED = SlopArmor.id("quickened");

    // By the entity, so a new one after death starts over.
    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    private Moves() {}

    private static final class State {
        private Vec3 at;
        private int still;
        private float fallen;
        private float lost;
        private int rooted;
        private int quickened;
        private int hidden;
        private double unseen;

        private boolean idle() {
            return rooted == 0 && quickened == 0 && hidden == 0;
        }
    }

    static void tick(MinecraftServer server) {
        ArmorConfig.Effects settings = ArmorConfig.file().get().effects();
        // A copy: an effect of another mod may make a player leave.
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            State state = STATES.get(player);
            boolean worn =
                    player.isAlive()
                            && !player.isSpectator()
                            && Gear.worn(player).stream()
                                    .anyMatch(piece -> !piece.effects().isEmpty());
            if (state == null) {
                if (!worn) {
                    continue;
                }
                state = new State();
                state.at = player.position();
                STATES.put(player, state);
            }
            // The possessed don't stand still, they are held; their body does the walking.
            if (worn && !Held.is(player)) {
                watch(player, state, settings);
            } else {
                state.still = 0;
                state.fallen = 0;
                unroot(player, state);
                state.hidden = 0;
            }
            state.at = player.position();
            runOut(player, state);
            if (!worn && state.idle()) {
                STATES.remove(player);
            }
        }
    }

    private static void watch(ServerPlayer player, State state, ArmorConfig.Effects settings) {
        boolean moved = player.isPassenger() || player.position().distanceToSqr(state.at) > STEP;
        state.still = moved ? 0 : state.still + 1;
        if (moved) {
            unroot(player, state);
        }
        if (moved || !player.isShiftKeyDown() || struck(player)) {
            state.hidden = 0;
        }
        int since = state.still - (int) Math.round(settings.stillSeconds() * 20);
        if (since >= 0 && since % INTERVAL == 0 && player.onGround()) {
            Effects.fire(ArmorEffects.STAND, player, null);
            if (player.isShiftKeyDown() && !struck(player)) {
                Effects.fire(ArmorEffects.SNEAK, player, null);
            }
        }
        if (player.fallDistance > 0) {
            state.fallen = player.fallDistance;
        } else if (state.fallen > 0) {
            boolean landed = player.onGround() && !player.isInWater();
            if (landed && state.fallen >= settings.fallBlocks()) {
                Effects.fire(ArmorEffects.LAND, player, null);
            }
            state.fallen = 0;
        }
        if (moved && player.isSprinting() && player.tickCount % INTERVAL == 0) {
            Effects.fire(ArmorEffects.SPRINT, player, null);
        }
    }

    /** Whether the player attacked just now. */
    private static boolean struck(ServerPlayer player) {
        return player.getLastHurtMob() != null
                && player.tickCount - player.getLastHurtMobTimestamp() < 20;
    }

    private static void runOut(ServerPlayer player, State state) {
        if (state.rooted > 0 && --state.rooted == 0) {
            remove(player, Attributes.KNOCKBACK_RESISTANCE, ROOTED);
        }
        if (state.quickened > 0 && --state.quickened == 0) {
            remove(player, Attributes.MOVEMENT_SPEED, QUICKENED);
        }
        if (state.hidden > 0) {
            state.hidden--;
        }
    }

    private static void unroot(ServerPlayer player, State state) {
        if (state.rooted > 0) {
            state.rooted = 0;
            remove(player, Attributes.KNOCKBACK_RESISTANCE, ROOTED);
        }
    }

    private static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(
                player,
                key -> {
                    State state = new State();
                    state.at = key.position();
                    return state;
                });
    }

    /** Pushed less until the player moves. */
    static void root(ServerPlayer player, double part) {
        state(player).rooted = LASTS;
        set(
                player,
                Attributes.KNOCKBACK_RESISTANCE,
                new AttributeModifier(
                        ROOTED, Math.min(1, part), AttributeModifier.Operation.ADD_VALUE));
    }

    static void quicken(ServerPlayer player, double part, double seconds) {
        state(player).quickened = (int) Math.round(seconds * 20);
        set(
                player,
                Attributes.MOVEMENT_SPEED,
                new AttributeModifier(
                        QUICKENED, part, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    /** Noticed from less far away until the player moves, stands up or strikes. */
    static void hide(ServerPlayer player, double part) {
        State state = state(player);
        state.hidden = LASTS;
        state.unseen = Math.clamp(part, 0, 1);
    }

    /** The part of the usual distance from which mobs notice the player. */
    public static double visible(LivingEntity entity) {
        State state = entity instanceof ServerPlayer player ? STATES.get(player) : null;
        return state == null || state.hidden == 0 ? 1 : 1 - state.unseen;
    }

    /** What a hit took from the player's health, after armor. */
    public static void lost(LivingEntity entity, float amount) {
        if (entity instanceof ServerPlayer player) {
            State state = STATES.get(player);
            if (state != null) {
                state.lost = amount;
            }
        }
    }

    /** After a hit the player survived. */
    static void hurt(ServerPlayer player, Entity attacker, Vec3 from) {
        State state = STATES.get(player);
        if (state == null || !(attacker instanceof LivingEntity foe) || foe == player) {
            return;
        }
        float lost = state.lost;
        state.lost = 0;
        if (Held.is(player) || !(lost > 0)) {
            return;
        }
        if (lost >= player.getMaxHealth() * ArmorConfig.file().get().effects().heavyHit()) {
            Effects.fire(ArmorEffects.HEAVILY_HURT, player, foe);
        }
        Vec3 to = (from == null ? foe.position() : from).subtract(player.position());
        Vec3 look = Vec3.directionFromRotation(0, player.getYHeadRot());
        if (look.x * to.x + look.z * to.z < 0) {
            Effects.fire(ArmorEffects.HURT_FROM_BEHIND, player, foe);
        }
    }

    private static void set(
            ServerPlayer player, Holder<Attribute> attribute, AttributeModifier modifier) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null && !modifier.equals(instance.getModifier(modifier.id()))) {
            instance.addOrUpdateTransientModifier(modifier);
        }
    }

    private static void remove(
            ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(id);
        }
    }

    static void clear() {
        STATES.clear();
    }
}
