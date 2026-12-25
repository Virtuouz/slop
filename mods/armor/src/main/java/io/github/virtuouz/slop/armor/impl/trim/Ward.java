package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;

/**
 * Negative effects end sooner.
 *
 * @param part the part of their time that is gone
 * @param bosses how much of that is left against a boss
 */
public record Ward(List<Double> part, double bosses) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("shorten_harmful");
    static final MapCodec<Ward> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("part", 0, 1)
                                            .fieldOf("part")
                                            .forGetter(Ward::part),
                                    DataCodecs.number("bosses", 0, 1)
                                            .optionalFieldOf("bosses", 0.5)
                                            .forGetter(Ward::bosses))
                            .apply(i, Ward::new));

    /** For effects of other mods that are a rule of theirs and no ailment. */
    private static final TagKey<MobEffect> LASTS =
            TagKey.create(Registries.MOB_EFFECT, SlopArmor.id("not_shortened"));

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(ID, value(step), RuleText.number(bosses * 100));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.percent(part, step) + "%");
    }

    /** What the player gets instead of this effect. */
    static MobEffectInstance shorten(ServerPlayer player, MobEffectInstance effect, Entity source) {
        MobEffect kind = effect.getEffect().value();
        if (kind.getCategory() != MobEffectCategory.HARMFUL
                || kind.isInstantenous()
                || effect.isInfiniteDuration()
                || effect.getEffect().is(LASTS)) {
            return effect;
        }
        return Trims.rule(player, Ward.class)
                .map(ward -> {
                    double part = ward.rule().part.get(ward.step() - 1);
                    if (fromBoss(source)) {
                        part *= ward.rule().bosses;
                    }
                    return Lasting.times(effect, 1 - part);
                })
                .orElse(effect);
    }

    private static boolean fromBoss(Entity source) {
        Entity from =
                source instanceof TraceableEntity thrown && thrown.getOwner() != null
                        ? thrown.getOwner()
                        : source;
        return from instanceof LivingEntity living && Effects.isBoss(living);
    }
}
