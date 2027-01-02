package io.github.virtuouz.slop.combat.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.api.StepWay;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public record ShieldMove(double reach, double angle, double push, int recovery, double travel) {
    public static final Codec<ShieldMove> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.doubleRange(.1, 5)
                                            .fieldOf("reach")
                                            .forGetter(ShieldMove::reach),
                                    Codec.doubleRange(1, 180)
                                            .fieldOf("angle")
                                            .forGetter(ShieldMove::angle),
                                    Codec.doubleRange(0, 2)
                                            .fieldOf("push")
                                            .forGetter(ShieldMove::push),
                                    Codec.intRange(7, 100)
                                            .fieldOf("recovery")
                                            .forGetter(ShieldMove::recovery),
                                    Codec.doubleRange(0, 4)
                                            .optionalFieldOf("travel", 0d)
                                            .forGetter(ShieldMove::travel))
                            .apply(i, ShieldMove::new));

    public static String name(StepWay way) {
        return switch (way) {
            case NONE -> "bash";
            case FORWARD -> "advance";
            case LEFT, RIGHT -> "rim";
            case BACK -> "";
        };
    }

    public static Optional<ShieldMove> of(Player player, StepWay way) {
        if (way == StepWay.BACK) return Optional.empty();
        return player.registryAccess()
                .registry(CombatData.SHIELD_MOVES)
                .flatMap(registry ->
                        registry.getOptional(
                                ResourceLocation.fromNamespaceAndPath("slop_combat", name(way))))
                .flatMap(Loaded::value);
    }
}
