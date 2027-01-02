package io.github.virtuouz.slop.magic.impl.cast;

import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.SpellStates;
import io.github.virtuouz.slop.magic.impl.Focus;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.spell.Basic;
import io.github.virtuouz.slop.magic.impl.spell.BuiltIn;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;

/** The prototype and the four ornaments share the same release and split state. */
final class Shots {
    private static final ResourceLocation SHOT = SlopMagic.id("shot");
    private static final int COLOR = 0xCFC4E8;

    /** Close enough that all three strike whoever is a few steps away. */
    private static final double APART = Math.toRadians(7);

    private Shots() {}

    static void shoot(ServerPlayer player, MagicConfig config) {
        shoot(player, config, new StaffKit.Release(1, 1), 0);
    }

    static void shoot(
            ServerPlayer player, MagicConfig config, StaffKit.Release release, double push) {
        player.serverLevel()
                .playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.AMETHYST_BLOCK_HIT,
                        SoundSource.PLAYERS,
                        0.7F,
                        1.5F);
        boolean forceStaff = ForceStaff.isForceStaff(player.getMainHandItem());
        Optional<SpellStates.Given> split =
                forceStaff ? Optional.empty() : SpellStates.get(player, BuiltIn.SPLIT_SHOTS);
        Optional<Basic> basic =
                player.getMainHandItem().getItem() instanceof Focus
                        ? Optional.of(Basic.of(player, push, release.scale()))
                        : Optional.empty();
        if (basic.isPresent())
            player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        if (split.isEmpty()) {
            shoot(player, config, basic, release.power(), 0, COLOR, Map.of(), Optional.empty());
            return;
        }
        for (int side = -1; side <= 1; side++) {
            shoot(
                    player,
                    config,
                    basic,
                    split.get().amount(),
                    side * APART,
                    split.get().cast().color(),
                    split.get().cast().painters(),
                    split.get().cast().texture());
        }
    }

    private static void shoot(
            ServerPlayer player,
            MagicConfig config,
            Optional<Basic> basic,
            double part,
            double turned,
            int color,
            Map<String, ResourceLocation> painters,
            Optional<ResourceLocation> texture) {
        MagicConfig.Bolt bolt = config.bolt();
        Vec3 look = player.getLookAngle().yRot((float) turned);
        Source source = new Source(SHOT, 1, (basic.isPresent() ? 1 : bolt.damage()) * part, false);
        Cast cast =
                new Cast(
                        player,
                        player.serverLevel(),
                        SHOT,
                        basic.map(Basic::color).orElse(color),
                        source,
                        new Grown(Set.of(), 1),
                        player.getEyePosition(),
                        look,
                        player.position(),
                        Optional.empty(),
                        basic.filter(Basic::fire).isPresent()
                                ? Map.of("bolt", SlopMagic.id("fireball"))
                                : painters,
                        texture);
        if (basic.isPresent()) basic.get().shoot(cast, bolt);
        else BuiltIn.shot(bolt.speed(), bolt.range()).run(cast);
    }
}
