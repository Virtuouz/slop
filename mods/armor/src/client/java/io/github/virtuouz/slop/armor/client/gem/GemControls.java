package io.github.virtuouz.slop.armor.client.gem;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.gem.Air;
import io.github.virtuouz.slop.armor.impl.gem.ArmorGems;
import io.github.virtuouz.slop.armor.impl.gem.Asleep;
import io.github.virtuouz.slop.armor.impl.gem.Cling;
import io.github.virtuouz.slop.armor.impl.gem.Coffin;
import io.github.virtuouz.slop.armor.impl.gem.GemItem;
import io.github.virtuouz.slop.armor.impl.gem.GemMove;
import io.github.virtuouz.slop.armor.impl.gem.Leap;
import io.github.virtuouz.slop.armor.impl.gem.Patience;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * What a gem does with the player's own keys. A player's game moves them, so it leaps and clings by
 * itself and tells the server, which checks.
 */
public final class GemControls {
    /** Two presses of the sneak key within this many ticks are one sign. */
    private static final int TWICE = 7;

    private static final Cling CLING = new Cling();
    private static final List<GemMove.Kind> TOLD = new ArrayList<>();

    // As they were a tick ago.
    private static boolean jumped;
    private static boolean sneaked;
    private static int sneakedAt = -TWICE - 1;

    private static boolean leapt;
    private static boolean pressed;
    private static double rising;

    private GemControls() {}

    public static void register() {
        ItemProperties.register(
                GemItem.ITEM,
                SlopArmor.id("gem"),
                (stack, level, entity, seed) -> {
                    var world = level != null ? level : Minecraft.getInstance().level;
                    return world == null
                            ? 0
                            : GemItem.data(world.registryAccess(), stack)
                                    .map(gem -> gem.model() / 100.0F)
                                    .orElse(0.0F);
                });
        ClientPlayNetworking.registerGlobalReceiver(
                Asleep.TYPE,
                (asleep, context) -> {
                    var level = context.client().level;
                    if (level != null
                            && level.getEntity(asleep.player()) instanceof Player player) {
                        Asleep.show(player, asleep.ticks());
                    }
                });
        ClientPreAttackCallback.EVENT.register((client, player, clicks) -> Asleep.is(player));
        Optional<KeyMapping> skill =
                ArmorGems.hasSkillKey()
                        ? Optional.empty()
                        : Optional.of(
                                KeyBindingHelper.registerKeyBinding(
                                        new KeyMapping(
                                                "key.slop_armor.skill",
                                                InputConstants.Type.KEYSYM,
                                                GLFW.GLFW_KEY_V,
                                                "key.categories.slop_armor")));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (skill.isPresent() && skill.get().consumeClick()) {
                TOLD.add(GemMove.Kind.SKILL);
            }
            if (client.player != null) {
                leap(client.player);
            }
            // After the game told the server how the player stands and moves.
            if (client.player != null && ClientPlayNetworking.canSend(GemMove.TYPE)) {
                TOLD.forEach(kind -> ClientPlayNetworking.send(new GemMove(kind)));
            }
            TOLD.clear();
        });
    }

    /** From the mixin: the keys are read, and nothing has moved yet. */
    public static void read(LocalPlayer player) {
        Input input = player.input;
        boolean jump = input.jumping && !jumped;
        jumped = input.jumping;
        pressed = false;
        sneakTwice(player, input.shiftKeyDown);
        if (Asleep.is(player)) {
            CLING.end();
            hold(input);
            return;
        }
        if (!Air.free(player)) {
            leapt = false;
            CLING.land();
            return;
        }
        if (CLING.clinging()) {
            cling(player, input, jump);
            return;
        }
        if (jump) {
            pressed = true;
            rising = player.getDeltaMovement().y;
        } else if (input.shiftKeyDown
                && player.getDeltaMovement().y <= 0
                && Air.awayFromWall(player) != null) {
            ArmorGems.active(player, Patience.class)
                    .filter(gem -> CLING.start(gem.most()))
                    .ifPresent(gem -> {
                        TOLD.add(GemMove.Kind.CLING);
                        hold(input);
                        player.setDeltaMovement(Vec3.ZERO);
                    });
        }
    }

    private static void cling(LocalPlayer player, Input input, boolean jump) {
        Vec3 away = Air.awayFromWall(player);
        Patience gem = ArmorGems.active(player, Patience.class).orElse(null);
        if (gem != null && away != null && !jump && input.shiftKeyDown && CLING.hold(gem.most())) {
            hold(input);
            player.setDeltaMovement(Vec3.ZERO);
            return;
        }
        CLING.end();
        TOLD.add(GemMove.Kind.LET_GO);
        if (jump && gem != null && away != null) {
            player.setDeltaMovement(away.scale(gem.away()).add(0, gem.up(), 0));
        }
    }

    private static void sneakTwice(LocalPlayer player, boolean sneaks) {
        // Where a press switches sneaking on or off, both are presses.
        boolean press =
                sneaks != sneaked
                        && (sneaks || Minecraft.getInstance().options.toggleCrouch().get());
        sneaked = sneaks;
        if (!press || player.getAbilities().flying || player.isPassenger()) {
            return;
        }
        int since = player.tickCount - sneakedAt;
        sneakedAt = player.tickCount;
        if (since >= 0
                && since <= TWICE
                && !Asleep.is(player)
                && ArmorGems.active(player, Coffin.class).isPresent()) {
            sneakedAt = -TWICE - 1;
            TOLD.add(GemMove.Kind.SLEEP);
        }
    }

    /**
     * At the end of the tick: if another mod answered the same press with a jump of its own, this
     * one is kept for the next.
     */
    private static void leap(LocalPlayer player) {
        if (!pressed) {
            return;
        }
        pressed = false;
        Vec3 now = player.getDeltaMovement();
        if (leapt || !Air.free(player) || now.y > rising + 0.1) {
            return;
        }
        ArmorGems.active(player, Leap.class)
                .ifPresent(gem -> {
                    leapt = true;
                    player.setDeltaMovement(now.x, gem.speed(), now.z);
                    TOLD.add(GemMove.Kind.LEAP);
                });
    }

    private static void hold(Input input) {
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
    }
}
