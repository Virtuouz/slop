package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * Splash potions leave a cloud besides their splash. It is the game's own cloud, so it does to
 * whoever stands in it what a lingering potion would.
 *
 * @param seconds how long it stays
 */
public record LeftCloud(List<Double> seconds) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("leave_cloud");
    static final MapCodec<LeftCloud> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("seconds", 0.5, 60)
                                            .fieldOf("seconds")
                                            .forGetter(LeftCloud::seconds))
                            .apply(i, LeftCloud::new));

    private static final float RADIUS = 3;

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
        return Component.translatable("trim.slop_armor.seconds", RuleText.number(seconds, step));
    }

    /** A potion that isn't a lingering one has splashed. */
    public static void splashed(ThrownPotion potion) {
        if (!(potion.getOwner() instanceof ServerPlayer player)) {
            return;
        }
        PotionContents contents =
                potion.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        if (!contents.hasEffects()) {
            return;
        }
        Trims.rule(player, LeftCloud.class)
                .ifPresent(active -> {
                    int ticks = (int) Math.round(active.rule().seconds.get(active.step() - 1) * 20);
                    AreaEffectCloud cloud =
                            new AreaEffectCloud(
                                    potion.level(), potion.getX(), potion.getY(), potion.getZ());
                    cloud.setOwner(player);
                    cloud.setRadius(RADIUS);
                    cloud.setRadiusOnUse(-0.5F);
                    // The splash has only just reached everyone.
                    cloud.setWaitTime(10);
                    cloud.setDuration(ticks);
                    // To half its size, so that a short one is still of use at its end.
                    cloud.setRadiusPerTick(-RADIUS / 2 / ticks);
                    cloud.setPotionContents(contents);
                    potion.level().addFreshEntity(cloud);
                });
    }
}
