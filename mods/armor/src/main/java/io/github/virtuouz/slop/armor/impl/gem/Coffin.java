package io.github.virtuouz.slop.armor.impl.gem;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import java.util.List;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/**
 * Sneaking twice makes its owner stiff for a moment: they neither move nor strike, and hits do
 * less. Whatever else takes hold of them wakes them.
 *
 * @param seconds how long it lasts
 * @param less the part that is taken off hits
 * @param rest seconds from waking until the next time
 */
public record Coffin(double seconds, double less, double rest) implements GemBehavior {
    public static final ResourceLocation ID = SlopArmor.id("coffin_sleep");
    static final MapCodec<Coffin> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("seconds", 0.1, 30)
                                            .fieldOf("seconds")
                                            .forGetter(Coffin::seconds),
                                    DataCodecs.number("less", 0, 0.9)
                                            .fieldOf("less")
                                            .forGetter(Coffin::less),
                                    DataCodecs.number("rest", 0, 3600)
                                            .fieldOf("rest")
                                            .forGetter(Coffin::rest))
                            .apply(i, Coffin::new));

    @Override
    public ResourceLocation type() {
        return ID;
    }

    static final int COLOR = 0xA9AEB8;

    // While others are asked whether they hold somebody, this one doesn't answer.
    private static boolean askingOthers;

    static void register() {
        Held.when(player -> !askingOthers && asleep(player));
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> refusal(player));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> refusal(player));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> refusal(player));
        UseEntityCallback.EVENT.register((player, level, hand, target, hit) -> refusal(player));
        UseItemCallback.EVENT.register((player, level, hand) ->
                new InteractionResultHolder<>(refusal(player), player.getItemInHand(hand)));
    }

    private static InteractionResult refusal(Player player) {
        return Asleep.is(player) ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    @Override
    public List<Component> describe() {
        return List.of(
                GemSigns.line(ID, 1, GemSigns.text(seconds)),
                GemSigns.line(ID, 2, GemSigns.percent(less)),
                GemSigns.line(ID, 3, GemSigns.text(rest)));
    }

    public static boolean asleep(ServerPlayer player) {
        return GemState.known(player) && GemState.of(player).asleep;
    }

    /** Whether something other than this gem holds the player. */
    static boolean heldByOthers(ServerPlayer player) {
        askingOthers = true;
        try {
            return Held.is(player);
        } finally {
            askingOthers = false;
        }
    }

    private static boolean taken(ServerPlayer player) {
        return player.isPassenger() || player.isSleeping() || heldByOthers(player);
    }

    /** The player's game says that they sneaked twice. */
    public static boolean sleep(ServerPlayer player) {
        Coffin gem = ArmorGems.active(player, Coffin.class).orElse(null);
        GemState state = GemState.of(player);
        if (gem == null
                || state.asleep
                || !player.isAlive()
                || player.isSpectator()
                || player.isFallFlying()
                || taken(player)) {
            return false;
        }
        int now = player.server.getTickCount();
        if (now < state.sleepAgain) {
            GemSigns.resting(player, ID, state.sleepAgain);
            return false;
        }
        state.asleep = true;
        state.sleepUntil = now + GemSigns.ticks(gem.seconds);
        state.sleepAgain = state.sleepUntil + GemSigns.ticks(gem.rest);
        state.cling.end();
        state.thread = null;
        player.stopUsingItem();
        player.setSprinting(false);
        Asleep.tell(player, GemSigns.ticks(gem.seconds));
        GemSigns.around(player, player, COLOR, 16);
        GemSigns.sound(player, SoundEvents.CHEST_CLOSE, 1, 0.5F);
        GemSigns.message(player, ID, "asleep");
        return true;
    }

    @Override
    public float damaged(GemContext gem, DamageSource source, float amount) {
        ServerPlayer player = gem.owner();
        if (!asleep(player) || !GemSigns.isHit(source) || taken(player)) {
            return amount;
        }
        GemSigns.sound(player, SoundEvents.ANVIL_HIT, 0.4F, 0.5F);
        return (float) (amount * (1 - less));
    }

    static void tick(ServerPlayer player, GemState state) {
        if (!state.asleep) {
            return;
        }
        if (player.server.getTickCount() >= state.sleepUntil || taken(player)) {
            state.asleep = false;
            Asleep.tell(player, 0);
            GemSigns.sound(player, SoundEvents.CHEST_OPEN, 0.7F, 0.6F);
            GemSigns.message(player, ID, "awake");
        }
    }
}
