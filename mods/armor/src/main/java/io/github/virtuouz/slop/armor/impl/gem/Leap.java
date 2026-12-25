package io.github.virtuouz.slop.armor.impl.gem;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;

/**
 * One more jump in the air, and until its owner stands again every hit does more. A fall is not
 * forgotten by it.
 *
 * @param speed how fast it goes up, in blocks a tick; the game's own jump has 0.42
 * @param moreDamage the part that is added to hits
 */
public record Leap(double speed, double moreDamage) implements GemBehavior {
    public static final ResourceLocation ID = SlopArmor.id("dead_mans_leap");
    static final MapCodec<Leap> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("speed", 0.1, 2)
                                            .fieldOf("speed")
                                            .forGetter(Leap::speed),
                                    DataCodecs.number("more_damage", 0, 10)
                                            .fieldOf("more_damage")
                                            .forGetter(Leap::moreDamage))
                            .apply(i, Leap::new));

    @Override
    public ResourceLocation type() {
        return ID;
    }

    static final int COLOR = 0x8FBF9A;

    @Override
    public List<Component> describe() {
        return List.of(
                GemSigns.line(ID, 1),
                GemSigns.line(ID, 2, GemSigns.percent(moreDamage)),
                GemSigns.line(ID, 3));
    }

    /** The player's game says that it jumped. Returns whether that was right. */
    public static boolean leap(ServerPlayer player) {
        GemState state = GemState.of(player);
        if (ArmorGems.active(player, Leap.class).isEmpty()
                || state.leapt
                || state.cling.clinging()
                || Held.is(player)
                || !Air.free(player)) {
            return false;
        }
        state.leapt = true;
        state.fallen = player.fallDistance;
        Effects.ring(
                player.serverLevel(),
                GemSigns.dust(COLOR, 1.2F),
                player.position().add(0, 0.1, 0),
                0.6,
                0,
                14);
        GemSigns.sound(player, SoundEvents.SKELETON_AMBIENT, 0.6F, 0.6F);
        GemSigns.message(player, ID, "open");
        return true;
    }

    @Override
    public float damaged(GemContext gem, DamageSource source, float amount) {
        return GemState.of(gem.owner()).leapt && GemSigns.isHit(source)
                ? (float) (amount * (1 + moreDamage))
                : amount;
    }

    static void tick(ServerPlayer player, GemState state) {
        if (!state.leapt) {
            return;
        }
        if (!Air.free(player)) {
            state.leapt = false;
        } else if (player.hasEffect(MobEffects.SLOW_FALLING)
                || player.hasEffect(MobEffects.LEVITATION)
                || state.cling.clinging()) {
            state.fallen = 0;
        } else if (player.fallDistance < state.fallen) {
            // Going up makes the game forget the fall so far, and a leap would undo any.
            player.fallDistance = state.fallen;
        }
    }
}
