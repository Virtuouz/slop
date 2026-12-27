package io.github.virtuouz.slop.armor.impl.gem;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.combat.HitShare;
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

/**
 * Plates of bone grow while its owner doesn't attack. Each takes a part off one hit, and an attack
 * breaks them all.
 *
 * @param seconds how long one plate takes to grow
 * @param plates the most at a time, in whole ones
 * @param part what one plate takes off a hit
 */
public record PatientShell(double seconds, double plates, double part) implements GemBehavior {
    public static final ResourceLocation ID = SlopArmor.id("patient_shell");
    static final MapCodec<PatientShell> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("seconds", 0.5, 60)
                                            .fieldOf("seconds")
                                            .forGetter(PatientShell::seconds),
                                    DataCodecs.number("plates", 1, 10)
                                            .fieldOf("plates")
                                            .forGetter(PatientShell::plates),
                                    DataCodecs.number("part", 0, 0.9)
                                            .fieldOf("part")
                                            .forGetter(PatientShell::part))
                            .apply(i, PatientShell::new));

    @Override
    public ResourceLocation type() {
        return ID;
    }

    static final int COLOR = 0xE6D48A;

    @Override
    public List<Component> describe() {
        return List.of(
                GemSigns.line(ID, 1, GemSigns.text(seconds), most()),
                GemSigns.line(ID, 2, GemSigns.percent(part)),
                GemSigns.line(ID, 3));
    }

    private int most() {
        return (int) plates;
    }

    /** How many plates this player has. */
    public static int plates(ServerPlayer player) {
        return GemState.of(player).plates;
    }

    @Override
    public void attacked(GemContext gem) {
        ServerPlayer player = gem.owner();
        GemState state = GemState.of(player);
        state.calm = 0;
        if (state.plates > 0) {
            state.plates = 0;
            state.worn = 0;
            GemSigns.around(player, player, COLOR, 14);
            GemSigns.sound(player, SoundEvents.AMETHYST_BLOCK_BREAK, 0.8F, 0.7F);
            GemSigns.message(player, ID, "shed");
        }
    }

    @Override
    public float damaged(GemContext gem, DamageSource source, float amount) {
        ServerPlayer player = gem.owner();
        GemState state = GemState.of(player);
        if (state.plates == 0 || !(amount > 0) || !GemSigns.isHit(source)) {
            return amount;
        }
        // Of blows that are only a part of a swing, one plate takes as many as make a whole one.
        state.worn += Math.min(1, HitShare.of(source.getEntity()));
        if (state.worn > 1 - 1e-6) {
            state.worn = Math.max(0, state.worn - 1);
            state.plates--;
        }
        state.calm = 0;
        GemSigns.around(player, player, COLOR, 8);
        GemSigns.sound(player, SoundEvents.AMETHYST_BLOCK_BREAK, 1, 1);
        show(player, state.plates);
        return (float) (amount * (1 - part));
    }

    void tick(ServerPlayer player, GemState state) {
        if (state.plates >= most() || Coffin.heldByOthers(player)) {
            state.plates = Math.min(state.plates, most());
            state.calm = 0;
            return;
        }
        if (++state.calm >= GemSigns.ticks(seconds)) {
            state.calm = 0;
            state.plates++;
            Effects.ring(
                    player.serverLevel(),
                    GemSigns.dust(COLOR, 1),
                    player.position().add(0, 0.5 + state.plates * 0.4, 0),
                    0.55,
                    0,
                    12);
            GemSigns.sound(
                    player, SoundEvents.AMETHYST_BLOCK_PLACE, 0.6F, 0.7F + state.plates * 0.15F);
            show(player, state.plates);
        }
    }

    private void show(ServerPlayer player, int left) {
        GemSigns.message(
                player,
                ID,
                "plates",
                "\u25cf".repeat(left) + "\u25cb".repeat(Math.max(0, most() - left)));
    }
}
