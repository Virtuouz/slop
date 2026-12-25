package io.github.virtuouz.slop.armor.impl.gem;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

/**
 * Whoever hit its owner last does less to them, and everyone else more.
 *
 * @param seconds how long a hit is remembered
 * @param less the part that is taken off hits of the last one
 * @param more the part that is added to hits of others meanwhile
 */
public record OldGrudge(double seconds, double less, double more) implements GemBehavior {
    public static final ResourceLocation ID = SlopArmor.id("old_grudge");
    static final MapCodec<OldGrudge> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("seconds", 0.5, 120)
                                            .fieldOf("seconds")
                                            .forGetter(OldGrudge::seconds),
                                    DataCodecs.number("less", 0, 0.9)
                                            .fieldOf("less")
                                            .forGetter(OldGrudge::less),
                                    DataCodecs.number("more", 0, 10)
                                            .fieldOf("more")
                                            .forGetter(OldGrudge::more))
                            .apply(i, OldGrudge::new));

    @Override
    public ResourceLocation type() {
        return ID;
    }

    static final int COLOR = 0xC2512A;

    @Override
    public List<Component> describe() {
        return List.of(
                GemSigns.line(ID, 1, GemSigns.percent(less), GemSigns.text(seconds)),
                GemSigns.line(ID, 2, GemSigns.percent(more)));
    }

    @Override
    public float damaged(GemContext gem, DamageSource source, float amount) {
        ServerPlayer player = gem.owner();
        Entity foe = source.getEntity();
        if (!(amount > 0) || !GemSigns.isHit(source) || foe == player) {
            return amount;
        }
        GemState state = GemState.of(player);
        int now = player.server.getTickCount();
        boolean remembers = state.grudge != null && now < state.grudgeUntil;
        boolean same = remembers && foe.getUUID().equals(state.grudge);
        state.grudge = foe.getUUID();
        state.grudgeUntil = now + GemSigns.ticks(seconds);
        if (same) {
            GemSigns.around(player, player, COLOR, 6);
            GemSigns.sound(player, SoundEvents.NETHERITE_BLOCK_HIT, 0.8F, 0.6F);
            return (float) (amount * (1 - less));
        }
        GemSigns.message(player, ID, "holds", foe.getDisplayName());
        if (!remembers) {
            return amount;
        }
        GemSigns.sound(player, SoundEvents.NETHER_WART_BREAK, 0.8F, 0.6F);
        return (float) (amount * (1 + more));
    }
}
