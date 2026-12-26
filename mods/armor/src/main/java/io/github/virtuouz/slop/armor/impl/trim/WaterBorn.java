package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import java.util.List;
import java.util.function.IntUnaryOperator;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Swimming faster, breath that lasts, and clear sight under water.
 *
 * @param faster the part of the speed that is added
 * @param air how many times as long the air lasts, 0 for without end
 */
public record WaterBorn(List<Double> faster, List<Double> air) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("water_born");
    static final MapCodec<WaterBorn> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("faster", 0, 10)
                                            .fieldOf("faster")
                                            .forGetter(WaterBorn::faster),
                                    TrimRules.steps("air", 0, 1000)
                                            .fieldOf("air")
                                            .forGetter(WaterBorn::air))
                            .apply(i, WaterBorn::new));

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        double lasts = air.get(step - 1);
        return RuleText.line(
                ID,
                value(step),
                lasts == 0
                        ? Component.translatable("rule.slop_armor.water_born.endless")
                        : Component.translatable(
                                "rule.slop_armor.water_born.air", RuleText.number(lasts)));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.percent(faster, step) + "%");
    }

    /** How many times as fast somebody swims. */
    public static double speed(LivingEntity entity) {
        return entity instanceof Player player
                ? Trims.rule(player, WaterBorn.class)
                        .map(born -> 1 + born.rule().faster.get(born.step() - 1))
                        .orElse(1.0)
                : 1;
    }

    /**
     * How hard the look pulls a swimmer up or down, for a speed this many times as high. Water
     * takes a fifth of the vertical speed each tick, so twice the pull wouldn't be twice the speed.
     *
     * @param pull what the game uses
     */
    public static double pull(LivingEntity entity, double pull) {
        double times = speed(entity);
        if (times == 1) {
            return pull;
        }
        double fastest = Math.min(0.9, times * 0.8 * pull / (0.2 + 0.8 * pull));
        return 0.25 * fastest / (1 - fastest);
    }

    /**
     * The air left after a tick without any.
     *
     * @param breathe what the game does, with Respiration and all
     */
    public static int breathe(LivingEntity entity, int left, IntUnaryOperator breathe) {
        double lasts =
                entity instanceof Player player
                        ? Trims.rule(player, WaterBorn.class)
                                .map(born -> born.rule().air.get(born.step() - 1))
                                .orElse(1.0)
                        : 1;
        if (lasts == 0) {
            return left;
        }
        // Only so many of the ticks count, evenly and not by chance.
        long now = entity.tickCount;
        boolean counts = lasts <= 1 || Math.floor((now + 1) / lasts) > Math.floor(now / lasts);
        return counts ? breathe.applyAsInt(left) : left;
    }

    public static boolean seesClearly(Player player) {
        return Trims.rule(player, WaterBorn.class).isPresent();
    }
}
