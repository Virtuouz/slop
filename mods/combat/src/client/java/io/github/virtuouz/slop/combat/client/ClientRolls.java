package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.client.move.ClientTrace;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.EvadeGrant;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.RollCurve;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.Profile.Response;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.engine.Evade;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.net.RollMessage;
import io.github.virtuouz.slop.combat.impl.net.RollReply;
import io.github.virtuouz.slop.combat.impl.net.RollSettingsMessage;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The roll in the player's own game. It moves the player at once and asks the server, which decides
 * about the cost and the protection. The movement is ordinary movement with walls, steps and falls,
 * only with its speed set.
 */
public final class ClientRolls {
    /** A press this long before a roll can start still counts. */
    private static final int REMEMBERED = 4;

    /** A roll may start this long after the ground was left, such as on the way down stairs. */
    private static final int GROUND_GRACE = 2;

    // In water and lava a roll is sluggish.
    private static final double IN_LIQUID = 0.6;

    private static final float CAMERA_DIP = 0.35F;

    private static final ResourceLocation SPRINTING =
            ResourceLocation.withDefaultNamespace("sprinting");

    @Nullable private static ClientRolls instance;

    private final KeyMapping key =
            new KeyMapping("key.slop_combat.roll", GLFW.GLFW_KEY_R, "key.categories.slop_combat");
    private final StaminaBar stamina;
    private final ClientSwings swings;
    private RollSettingsMessage settings = defaults();
    @Nullable private LocalPlayer player;
    private int duration = settings.ticks();
    private String comparison = "";
    private long showUntil;
    private int recovery = settings.restTicks();
    private int after;
    private long ticks;
    private long groundedAt;
    private long pressedAt = -1;
    private int number;
    @Nullable private EvadeGrant grant;
    // Keep the grant until its recorded expiry even after predicting the exit.
    private boolean spent;
    @Nullable private Evade evade;
    // The running roll.
    private long start = -1000;
    // The paid roll starts on the return stream at its acceptance, even after a long stall.
    private long accepted = -1000;
    // Whether it followed another one at once.
    private boolean second;
    private int moved;
    private long movedAt = Long.MIN_VALUE;
    private boolean canceled;
    private boolean moving;
    private boolean authored;
    private boolean sprinted;
    private boolean halting;
    private Vec3 direction = Vec3.ZERO;
    private double factor;

    private static RollSettingsMessage defaults() {
        return new RollSettingsMessage(25, 8, 8, 3.5F, false, 1);
    }

    private ClientRolls(StaminaBar stamina, ClientSwings swings) {
        this.stamina = stamina;
        this.swings = swings;
    }

    static void register(StaminaBar stamina, ClientSwings swings) {
        ClientRolls rolls = new ClientRolls(stamina, swings);
        instance = rolls;
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
                (graphics, delta) -> {
                    var client = Minecraft.getInstance();
                    if (client.getDebugOverlay().showDebugScreen()
                            && rolls.ticks < rolls.showUntil) {
                        graphics.drawString(
                                client.font,
                                "Duration / travel / protected / stamina / recovery / cooldown",
                                5,
                                graphics.guiHeight() - 64,
                                0xffedcf8d);
                        graphics.drawString(
                                client.font,
                                rolls.comparison,
                                5,
                                graphics.guiHeight() - 52,
                                0xffffffff);
                    }
                });
        Rolling.provideOwn(player -> player == rolls.player && rolling());
        KeyBindingHelper.registerKeyBinding(rolls.key);
        ClientTickEvents.END_CLIENT_TICK.register(rolls::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            rolls.settings = defaults();
            rolls.player = null;
        });
        ClientPlayNetworking.registerGlobalReceiver(
                RollSettingsMessage.TYPE, (message, context) -> rolls.settings = message);
        ClientPlayNetworking.registerGlobalReceiver(
                EvadeGrant.TYPE,
                (grant, context) -> {
                    if (context.player() == rolls.player
                            && grant.live(rolls.number, rolls.ticks - rolls.accepted)) {
                        rolls.grant = grant;
                        if (Live.on()) ClientTrace.dodge(context.player(), Kind.GRANT, grant);
                        if (!rolls.canceled
                                && rolls.evade != null
                                && rolls.evade.has(Response.PERFECT_DODGE)
                                && rolls.evade.grip().holds(rolls.player))
                            PlayerPoses.dodge(rolls.player);
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                RollReply.TYPE, (reply, context) -> rolls.answered(reply));
    }

    /** The server's confirmation for prediction of the local perfect_dodge response. */
    public static @Nullable EvadeGrant perfectDodge() {
        ClientRolls rolls = instance;
        return rolls != null
                        && rolls.player != null
                        && rolls.player.isAlive()
                        && !rolls.spent
                        && rolls.grant != null
                        && rolls.grant.live(rolls.number, rolls.ticks - rolls.accepted)
                ? rolls.grant
                : null;
    }

    /** Whether the player is in a roll, as far as their own game knows. */
    public static void linked() {
        if (instance != null && instance.authored) instance.canceled = true;
    }

    public static boolean steeringReply() {
        return rolling()
                && instance.evade != null
                && (instance.evade.has(Response.PERFECT_DODGE_LEFT)
                        || instance.evade.has(Response.PERFECT_DODGE_RIGHT));
    }

    static boolean rolling() {
        return instance != null
                && !instance.canceled
                && instance.ticks - instance.start < instance.duration;
    }

    static long guard() {
        if (instance == null) return 0;
        // A server push already interrupted both writers. Leave its velocity alone.
        if (instance.player != null
                && (instance.moving && instance.moved > 0 || ClientSteps.carrying())) {
            instance.player.setDeltaMovement(0, instance.player.getDeltaMovement().y, 0);
        }
        instance.pressedAt = -1;
        instance.halting = false;
        if (!rolling()) return 0;
        instance.moving = false;
        instance.canceled = true;
        return instance.start + instance.duration + instance.after - instance.ticks;
    }

    /** Whether the roll is moving this player right now. */
    public static boolean moves(Object entity) {
        return instance != null && instance.moving && instance.player == entity;
    }

    /** Before the player's movement in each tick: sets the speed the roll has now. */
    public static void move(Object entity) {
        if (moves(entity)) {
            instance.step();
        }
    }

    /** The server moved the player some other way, such as by a knockback: that counts. */
    public static void interrupt() {
        ClientSteps.stop();
        if (instance != null) {
            instance.moving = false;
        }
    }

    /** How far the view sinks for the roll, in blocks. It never turns or tilts. */
    public static float dip(float partialTick) {
        if (!rolling() || instance.authored || !Minecraft.getInstance().options.bobView().get()) {
            return 0;
        }
        double part = (instance.ticks - instance.start + partialTick) / instance.duration;
        return CAMERA_DIP * (float) Math.sin(Math.PI * Math.clamp(part, 0, 1));
    }

    private void tick(Minecraft client) {
        if (client.player != player) {
            // Joined, died or changed dimension.
            grant = null;
            player = client.player;
            start = -1000;
            moving = false;
            pressedAt = -1;
        }
        if (player == null || client.isPaused()) {
            return;
        }
        ticks++;
        if (evade != null && !evade.grip().holds(player)) evade = null;
        if (ticks - start == duration
                && !canceled
                && perfectDodge() != null
                && evade != null
                && evade.has(Response.PERFECT_DODGE)
                && evade.grip().holds(player)) {
            spent = true;
            OwnMove.exit(evade, duration);
        }
        if (Live.on()
                && grant != null
                && ticks - accepted == grant.lastAge() + 1L
                && player.isAlive()) {
            ClientTrace.dodge(player, Kind.EXPIRE, grant);
        }
        if (halting) {
            // Nobody is steering: the last step doesn't slide on past the roll's distance.
            halting = false;
            player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
        }
        // Push corrections can clear onGround while the server controls the fall.
        if (Knockdown.active(player)
                || player.onGround()
                || player.isInWater()
                || player.isInLava()) {
            groundedAt = ticks;
        }
        if (Rolling.replaced(player)) pressedAt = -1;
        while (key.consumeClick()) {
            if (Rolling.replaced(player)) continue;
            pressedAt = ticks;
        }
        // A blow that a roll waits for can take longer than a press is remembered.
        if (pressedAt >= 0 && ticks - pressedAt > REMEMBERED && !MoveKeys.rollWaits(player)) {
            pressedAt = -1;
        }
        if (pressedAt >= 0 && mayRoll(client)) {
            // The server has its say. This only spares a roll that it is sure to refuse.
            var vector = direction();
            var choice = Evade.select(player, vector, ticks != groundedAt);
            var move = choice == null ? null : choice.dodge();
            if (choice != null && choice.selected().air()) {
                if (!OwnMove.airReady(player, choice)) return;
            } else if (ticks - groundedAt > GROUND_GRACE) return;
            if (stamina.has(
                    player,
                    move == null ? settings.cost() : (float) move.cost() * settings.multiplier())) {
                start(client, vector, choice);
            } else {
                stamina.refused(client);
            }
            pressedAt = -1;
        }
    }

    private boolean mayRoll(Minecraft client) {
        return client.screen == null
                && ClientPlayNetworking.canSend(RollMessage.TYPE)
                && player.isAlive()
                && !Downed.is(player)
                && !player.isSpectator()
                && !player.isSleeping()
                && !player.isPassenger()
                && !player.isFallFlying()
                && !player.isAutoSpinAttack()
                && !player.getAbilities().flying
                && (!player.isUsingItem()
                        || player.getUseItem().getItem() instanceof DrawnBow
                        || player.getUseItem().getUseAnimation() == UseAnim.BLOCK)
                // A tick more than the server asks, so that an uneven line doesn't get refusals.
                && (Knockdown.active(player)
                        || rested()
                        || settings.second() && !second && ticks - start > duration)
                && (Knockdown.active(player) || swings.mayRoll());
    }

    private boolean rested() {
        return ticks - start > duration + recovery * (second ? 2 : 1);
    }

    private Vec3 direction() {
        float forward = player.input.forwardImpulse;
        float left = player.input.leftImpulse;
        if (Knockdown.active(player)) {
            var keys = Minecraft.getInstance().options;
            forward = (keys.keyUp.isDown() ? 1 : 0) - (keys.keyDown.isDown() ? 1 : 0);
            left = (keys.keyLeft.isDown() ? 1 : 0) - (keys.keyRight.isDown() ? 1 : 0);
        }
        if (forward == 0 && left == 0) {
            forward = -1;
        }
        double yaw = Math.toRadians(player.getYRot());
        return new Vec3(
                        left * Math.cos(yaw) - forward * Math.sin(yaw),
                        0,
                        forward * Math.cos(yaw) + left * Math.sin(yaw))
                .normalize();
    }

    private void start(Minecraft client, Vec3 vector, @Nullable Evade choice) {
        second = !Knockdown.active(player) && !rested();
        direction = vector;
        evade = choice;
        var move = choice == null ? null : choice.dodge();
        duration = move == null ? settings.ticks() : move.ticks();
        recovery = move == null ? settings.restTicks() : move.rest();
        factor = slowness(player);
        after = move == null ? 0 : move.after();
        swings.roll(duration + after);
        OwnMove.roll(duration + after);
        ClientBlocks.lower();
        if (player.getUseItem().getItem() instanceof DrawnBow) {
            player.stopUsingItem();
        } else if (player.isUsingItem()) {
            client.gameMode.releaseUsingItem(player);
        }
        sprinted = player.isSprinting();
        player.setSprinting(false);
        canceled = false;

        grant = null;
        spent = false;
        start = ticks;
        accepted = -1000;
        moved = 0;
        if (Live.on()) ClientTrace.input(player, Kind.KEY, "roll", number + 1, 0, 0, "");
        authored = move != null;
        moving = !authored;
        if (!moving) OwnMove.dodge(player, choice, duration, number + 1);
        else PlayerPoses.roll(player, direction.x, direction.z, duration);
        ClientPlayNetworking.send(
                new RollMessage(++number, (float) direction.x, (float) direction.z));
    }

    private void step() {
        // Re-entering travel cannot spend another part of the roll.
        if (movedAt == ticks) return;
        movedAt = ticks;
        double speed = RollCurve.step(moved++, duration, settings.distance() * factor);
        if (player.isInWater() || player.isInLava()) {
            speed *= IN_LIQUID;
        }
        player.setDeltaMovement(
                direction.x * speed, player.getDeltaMovement().y, direction.z * speed);
        if (moved >= duration) {
            moving = false;
            halting = player.input.forwardImpulse == 0 && player.input.leftImpulse == 0;
            // Who ran into the roll runs out of it, if they still press forward.
            if (sprinted && player.input.hasForwardImpulse()) {
                player.setSprinting(true);
            }
        }
    }

    /**
     * What slows the player also shortens a roll or an attack's step. What speeds them up doesn't
     * lengthen it, and the slowing of the swing itself doesn't count.
     */
    static double slowness(LocalPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return 1;
        }
        double value = speed.getValue();
        for (ResourceLocation id : new ResourceLocation[] {SPRINTING, Swings.SLOW}) {
            AttributeModifier modifier = speed.getModifier(id);
            if (modifier != null && modifier.amount() > -0.99) {
                value /= 1 + modifier.amount();
            }
        }
        return Math.clamp(value / player.getAbilities().getWalkingSpeed(), 0, 1);
    }

    private void answered(RollReply reply) {
        if (reply.number() != number || player == null) return;
        if (reply.accepted()) {
            if (accepted < 0) accepted = ticks;
            comparison = reply.comparison();
            showUntil = ticks + 80;
            OwnMove.correctRoll(reply.ticks() + reply.recovery() - duration - after);
            after = reply.recovery();
            duration = reply.ticks();
            recovery = reply.cooldown();
            if (canceled) return;
            if (authored != reply.authored()) {
                authored = reply.authored();
                moving = !authored && rolling();
                if (authored) PlayerPoses.stopRoll(player);
                else {
                    OwnMove.stockRoll();
                    moved = (int) (ticks - start);
                    if (moving)
                        PlayerPoses.roll(player, direction.x, direction.z, duration - moved);
                }
            }
            return;
        }
        if (reply.tired()) {
            stamina.refused(Minecraft.getInstance());
        }
        if (moving) {
            player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
        }
        moving = false;
        start = -1000;
        second = false;
        OwnMove.rollRefused();
        PlayerPoses.stopRoll(player);
    }
}
