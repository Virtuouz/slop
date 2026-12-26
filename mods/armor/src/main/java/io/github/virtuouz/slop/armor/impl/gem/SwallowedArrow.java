package io.github.virtuouz.slop.armor.impl.gem;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;

/**
 * Now and then a shot does only a part of its damage, and its owner's next hit gives the rest back.
 *
 * @param rest seconds from one shot that is swallowed to the next
 * @param part the part of the damage that is held
 * @param seconds how long it can be given back
 */
public record SwallowedArrow(double rest, double part, double seconds) implements GemBehavior {
    public static final ResourceLocation ID = SlopArmor.id("swallowed_arrow");
    static final MapCodec<SwallowedArrow> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("rest", 0, 3600)
                                            .fieldOf("rest")
                                            .forGetter(SwallowedArrow::rest),
                                    DataCodecs.number("part", 0, 0.9)
                                            .fieldOf("part")
                                            .forGetter(SwallowedArrow::part),
                                    DataCodecs.number("seconds", 0.5, 120)
                                            .fieldOf("seconds")
                                            .forGetter(SwallowedArrow::seconds))
                            .apply(i, SwallowedArrow::new));

    @Override
    public ResourceLocation type() {
        return ID;
    }

    static final int COLOR = 0x6FA3C8;

    @Override
    public List<Component> describe() {
        return List.of(
                GemSigns.line(ID, 1, GemSigns.text(rest), GemSigns.percent(part)),
                GemSigns.line(ID, 2, GemSigns.text(seconds)));
    }

    @Override
    public float damaged(GemContext gem, DamageSource source, float amount) {
        ServerPlayer player = gem.owner();
        GemState state = GemState.of(player);
        int now = player.server.getTickCount();
        if (!(amount > 0)
                || !(source.getDirectEntity() instanceof Projectile)
                || source instanceof SharedVein.Shared
                || now < state.swallowAgain) {
            return amount;
        }
        float held = (float) (amount * part);
        state.swallowAgain = now + GemSigns.ticks(rest);
        state.swallowed = (now < state.swallowedUntil ? state.swallowed : 0) + held;
        state.swallowedUntil = now + GemSigns.ticks(seconds);
        GemSigns.around(player, player, COLOR, 10);
        GemSigns.sound(player, SoundEvents.TRIDENT_HIT, 0.8F, 0.6F);
        GemSigns.message(player, ID, "held", GemSigns.text(state.swallowed));
        return amount - held;
    }

    @Override
    public void hit(GemContext gem, LivingEntity target, float damage) {
        ServerPlayer player = gem.owner();
        GemState state = GemState.of(player);
        if (state.swallowed <= 0 || !target.isAlive()) {
            return;
        }
        float held = state.swallowed;
        state.swallowed = 0;
        if (player.server.getTickCount() < state.swallowedUntil) {
            GemSigns.around(player, target, COLOR, 12);
            GemSigns.sound(target, SoundEvents.ARROW_HIT, 1, 0.6F);
            GemSigns.message(player, ID, "given", GemSigns.text(held));
            Effects.damage(player, target, held);
        }
    }

    static void tick(ServerPlayer player, GemState state) {
        if (state.swallowed > 0 && player.server.getTickCount() >= state.swallowedUntil) {
            state.swallowed = 0;
            GemSigns.message(player, ID, "gone");
        }
    }
}
