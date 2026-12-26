package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;

/**
 * The wearer senses like the Warden: their game shows what moves near them through walls. In the
 * end sculk and the Warden take them for one of their own.
 *
 * @param blocks how far they sense
 * @param kinFrom from which step sculk and the Warden leave them alone
 * @param strike seconds this is over for after they hurt a Warden
 */
public record SculkKin(List<Double> blocks, int kinFrom, double strike) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("sense_movement");
    static final MapCodec<SculkKin> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("blocks", 0, 128)
                                            .fieldOf("blocks")
                                            .forGetter(SculkKin::blocks),
                                    Codec.intRange(1, STEPS + 1)
                                            .optionalFieldOf("kin_from", 4)
                                            .forGetter(SculkKin::kinFrom),
                                    DataCodecs.number("strike", 0, 3600)
                                            .optionalFieldOf("strike", 60.0)
                                            .forGetter(SculkKin::strike))
                            .apply(i, SculkKin::new));

    static void register() {
        TrimRules.register(ID, CODEC);
        // The game tells this before the Warden looks for whoever it was.
        ServerLivingEntityEvents.AFTER_DAMAGE.register(
                (entity, source, base, taken, blocked) -> struck(entity, source));
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        MutableComponent text = RuleText.line(ID, value(step)).copy();
        return step >= kinFrom
                ? text.append(
                        Component.translatable(
                                "rule.slop_armor.sense_movement.kin", RuleText.number(strike)))
                : text;
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.number(blocks, step));
    }

    /** How far this player's game shows what moves, or 0. */
    public static double reach(Player player) {
        return Trims.rule(player, SculkKin.class)
                .map(kin -> kin.rule().blocks.get(kin.step() - 1))
                .orElse(0.0);
    }

    /** Whether sculk and the Warden take this one for theirs. */
    public static boolean isKin(Entity entity) {
        return entity instanceof ServerPlayer player
                && Trims.rule(player, SculkKin.class)
                        .filter(kin ->
                                kin.step() >= kin.rule().kinFrom
                                        && !Marks.within(player, ID, kin.rule().strike))
                        .isPresent();
    }

    private static void struck(LivingEntity target, DamageSource source) {
        if (target instanceof Warden && source.getEntity() instanceof ServerPlayer player) {
            if (isKin(player)) {
                player.displayClientMessage(
                        Component.translatable("trim.slop_armor.sense_movement.struck")
                                .withStyle(ChatFormatting.GRAY),
                        true);
            }
            Marks.set(player, ID);
        }
    }
}
