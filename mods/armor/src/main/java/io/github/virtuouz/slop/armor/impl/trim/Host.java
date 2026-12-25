package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * Drunk potions last longer, and players near get some of it.
 *
 * @param more the part of the time that is added
 * @param share what others get, as a part of the longer time
 * @param blocks how near they have to be
 */
public record Host(List<Double> more, double share, double blocks) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("share_potions");
    static final MapCodec<Host> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("more", 0, 100)
                                            .fieldOf("more")
                                            .forGetter(Host::more),
                                    DataCodecs.number("share", 0, 1)
                                            .optionalFieldOf("share", 0.5)
                                            .forGetter(Host::share),
                                    DataCodecs.number("blocks", 0, 64)
                                            .optionalFieldOf("blocks", 8.0)
                                            .forGetter(Host::blocks))
                            .apply(i, Host::new));

    // Who is drinking a potion right now. The server gives its effects in one call.
    private static ServerPlayer drinking;

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(
                ID, value(step), RuleText.number(blocks), RuleText.number(share * 100));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.percent(more, step) + "%");
    }

    /** Runs the game's own drinking. */
    public static ItemStack drink(
            LivingEntity drinker, ItemStack potion, Supplier<ItemStack> original) {
        if (!(drinker instanceof ServerPlayer player)) {
            return original.get();
        }
        var host = Trims.rule(player, Host.class);
        if (host.isEmpty()) {
            return original.get();
        }
        // Read before the bottle is empty.
        PotionContents contents =
                potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        ServerPlayer before = drinking;
        drinking = player;
        ItemStack left;
        try {
            left = original.get();
        } finally {
            drinking = before;
        }
        host.get().rule().pass(player, contents, host.get().step());
        return left;
    }

    private void pass(ServerPlayer from, PotionContents contents, int step) {
        double factor = (1 + more.get(step - 1)) * share;
        if (factor <= 0) {
            return;
        }
        for (ServerPlayer other : List.copyOf(from.serverLevel().players())) {
            if (other == from
                    || !other.isAlive()
                    || other.isSpectator()
                    || other.distanceToSqr(from) > blocks * blocks
                    // Not for the other side in a match.
                    || from.getTeam() != null && !from.isAlliedTo(other)) {
                continue;
            }
            contents.forEachEffect(effect -> {
                if (longer(effect)) {
                    other.addEffect(Lasting.times(effect, factor), from);
                }
            });
        }
    }

    private static boolean longer(MobEffectInstance effect) {
        MobEffect kind = effect.getEffect().value();
        return kind.isBeneficial() && !kind.isInstantenous();
    }

    static MobEffectInstance lengthen(ServerPlayer player, MobEffectInstance effect) {
        if (drinking != player || !longer(effect)) {
            return effect;
        }
        return Trims.rule(player, Host.class)
                .map(host -> Lasting.times(effect, 1 + host.rule().more.get(host.step() - 1)))
                .orElse(effect);
    }
}
