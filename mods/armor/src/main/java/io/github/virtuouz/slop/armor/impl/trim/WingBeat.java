package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Elytra beat once when their wearer jumps in the air, and push as a rocket does.
 *
 * @param rest seconds until the next beat
 * @param push seconds the push lasts
 */
public record WingBeat(List<Double> rest, double push) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("beat_wings");
    static final MapCodec<WingBeat> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("rest", 0, 3600)
                                            .fieldOf("rest")
                                            .forGetter(WingBeat::rest),
                                    DataCodecs.number("push", 0.05, 10)
                                            .optionalFieldOf("push", 0.6)
                                            .forGetter(WingBeat::push))
                            .apply(i, WingBeat::new));

    private static final Map<ServerPlayer, Integer> BEATING = new WeakHashMap<>();

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(ID, RuleText.number(rest, step));
    }

    @Override
    public Component value(int step) {
        return Component.translatable("trim.slop_armor.seconds", RuleText.number(rest, step));
    }

    /** Elytra have no trims, so with three pieces they count as the fourth. */
    @Override
    public int pieces(int trimmed, Iterable<ItemStack> armor) {
        if (trimmed == 3) {
            for (ItemStack stack : armor) {
                if (stack.getItem() instanceof ElytraItem) {
                    return 4;
                }
            }
        }
        return trimmed;
    }

    /** The player's game says they pressed jump while gliding. */
    static void ask(ServerPlayer player) {
        var beat = Trims.rule(player, WingBeat.class);
        if (beat.isEmpty() || !player.isAlive() || !player.isFallFlying() || Held.is(player)) {
            return;
        }
        int rests = Marks.left(player, ID, beat.get().rule().rest.get(beat.get().step() - 1));
        if (rests > 0) {
            player.displayClientMessage(
                    Component.translatable("trim.slop_armor.beat_wings.rests", (rests + 19) / 20)
                            .withStyle(ChatFormatting.GRAY),
                    true);
            return;
        }
        if (!MayMove.ask(new MayMove.Request(player, ID, Optional.empty()))) {
            return;
        }
        int ticks = Math.max(1, (int) Math.round(beat.get().rule().push * 20));
        Marks.set(player, ID);
        BEATING.put(player, ticks);
        // Flying is up to the player's own game, as with a rocket.
        ServerPlayNetworking.send(player, new BeatMessage(ticks));
        player.level()
                .playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.ENDER_DRAGON_FLAP,
                        SoundSource.PLAYERS,
                        0.8F,
                        1.3F);
    }

    /** What a rocket does to whoever it carries, for one tick. */
    public static void push(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 now = player.getDeltaMovement();
        player.setDeltaMovement(
                now.add(look.scale(0.1)).add(look.scale(1.5).subtract(now).scale(0.5)));
    }

    static void tick(ServerPlayer player) {
        Integer left = BEATING.get(player);
        if (left == null) {
            return;
        }
        if (left <= 0 || !player.isFallFlying()) {
            BEATING.remove(player);
            return;
        }
        BEATING.put(player, left - 1);
        // Two thin lights where the tips of the wings go through the air.
        Vec3 ahead = player.getLookAngle();
        Vec3 aside = ahead.cross(new Vec3(0, 1, 0));
        aside = aside.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : aside.normalize();
        for (int side = -1; side <= 1; side += 2) {
            Effects.fling(
                    player.serverLevel(),
                    ParticleTypes.END_ROD,
                    player.position().add(aside.scale(side * 1.1)).add(0, 0.3, 0),
                    ahead.scale(-0.05));
        }
    }
}
