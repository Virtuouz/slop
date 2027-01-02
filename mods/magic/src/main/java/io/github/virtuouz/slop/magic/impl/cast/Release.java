package io.github.virtuouz.slop.magic.impl.cast;

import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.Parts;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.data.Spell;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The one way a spell is cast, whatever with. */
public final class Release {
    private Release() {}

    public static boolean cast(ServerPlayer caster, ResourceLocation spell, Source source) {
        return MagicData.spell(caster.registryAccess(), spell)
                .filter(known -> cast(caster, known, source))
                .isPresent();
    }

    /**
     * @param known the spell as it was when the player began, whatever became of its file since
     */
    static boolean cast(ServerPlayer caster, MagicData.Known known, Source source) {
        if (!mayCast(caster)
                || source.rests() && Cooldowns.left(caster, known.id()) > 0
                || !Spells.BEFORE.invoker().allow(caster, known.id(), source)) {
            return false;
        }
        Spell spell = known.spell();
        Cast cast = aimed(caster, known, source);
        if (spell.obstacle(cast.level(), cast.place()).isPresent()) {
            return false;
        }
        if (source.rests()) {
            Cooldowns.start(
                    caster,
                    known.id(),
                    MagicConfig.ticks(spell.cooldown() * MagicConfig.get().cooldownFactor()));
        }
        Parts.SPELLS.enter();
        try {
            spell.sound()
                    .ifPresent(sound ->
                            cast.level()
                                    .playSound(
                                            null,
                                            caster.blockPosition(),
                                            sound.value(),
                                            SoundSource.PLAYERS,
                                            1,
                                            0.8F));
            Runs.guarded(
                    cast,
                    () -> {
                        SpellAction.runAll(spell.actions(), cast);
                        Spells.AFTER.invoker().cast(cast);
                        return true;
                    });
        } finally {
            Parts.SPELLS.exit();
        }
        return true;
    }

    private static Cast aimed(ServerPlayer caster, MagicData.Known known, Source source) {
        Spell spell = known.spell();
        Grown grown = spell.grown(source.strength());
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        Vec3 place =
                spell.aim()
                        .map(range ->
                                GroundAim.find(caster, eye, look, grown.of(Grows.RANGE, range)))
                        .orElse(caster.position());
        return new Cast(
                caster,
                caster.serverLevel(),
                known.id(),
                spell.color(),
                source,
                grown,
                eye,
                look,
                place,
                Optional.empty(),
                spell.painters(),
                spell.texture());
    }

    static boolean mayCast(ServerPlayer player) {
        return player.isAlive()
                && !player.isRemoved()
                && !Channel.active(player)
                && !player.isSpectator()
                && !player.isSleeping()
                && (!ForceStaff.isForceStaff(player.getMainHandItem())
                        || (Stagger.recovery(player) == null
                                && Cooldowns.left(player, ForceStaff.REEL) == 0))
                && !Held.is(player);
    }
}
