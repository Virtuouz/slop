package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The wearer sees in the dark, and may look endermen in the eyes.
 *
 * @param sight how bright, as a part of Night Vision
 */
public record NightEyes(List<Double> sight) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("night_eyes");
    static final MapCodec<NightEyes> CODEC =
            TrimRules.steps("sight", 0, 1).fieldOf("sight").xmap(NightEyes::new, NightEyes::sight);

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(ID, value(step));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.percent(sight, step) + "%");
    }

    /** From 0 to 1. Darkness and Blindness are stronger than any trim. */
    public static float sight(LivingEntity entity) {
        if (!(entity instanceof Player player)
                || player.hasEffect(MobEffects.DARKNESS)
                || player.hasEffect(MobEffects.BLINDNESS)) {
            return 0;
        }
        return Trims.rule(player, NightEyes.class)
                .map(eyes -> eyes.rule().sight.get(eyes.step() - 1).floatValue())
                .orElse(0F);
    }

    public static boolean calmsEndermen(Player player) {
        return Trims.rule(player, NightEyes.class).isPresent();
    }
}
