package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.AttackKind;
import io.github.virtuouz.slop.bosses.attack.AttackKinds;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/**
 * All that Bula can do. Which comes when, and every number, is in {@code
 * data/slop_bosses/boss_fight/bula.json}.
 */
public final class BulaAttacks {
    /** The ray of the eye. It is where the ray meets the ground. */
    public static final ResourceLocation GAZE_RAY = SlopBosses.id("bula/gaze_ray");

    /** A spiral on the ground that turns faster, and bursts. */
    public static final ResourceLocation VORTEX_SPIRAL = SlopBosses.id("bula/vortex_spiral");

    /** One way of the crescent, at its start: the line that warns, and the blade. */
    public static final ResourceLocation CRESCENT = SlopBosses.id("bula/crescent");

    /** All rings of the sun, in their middle. */
    public static final ResourceLocation FIRE_RINGS = SlopBosses.id("bula/fire_rings");

    /** One row of horses with its lanes, at the start of the middle of the row. */
    public static final ResourceLocation HORSES = SlopBosses.id("bula/horses");

    private BulaAttacks() {}

    public static void register() {
        add("gaze", Instrument.EYE, GazeAttack.Numbers.CODEC, GazeAttack::new)
                .hurtsWith(GazeAttack.DAMAGE);
        add("vortex", Instrument.STAFF, VortexAttack.Numbers.CODEC, VortexAttack::new)
                .hurtsWith(VortexAttack.DAMAGE)
                .checked(VortexAttack::problem);
        add("severance", Instrument.MOON, SeveranceAttack.Numbers.CODEC, SeveranceAttack::new)
                .hurtsWith(SeveranceAttack.DAMAGE);
        add("judgment", Instrument.SUN, JudgmentAttack.Numbers.CODEC, JudgmentAttack::new)
                .hurtsWith(JudgmentAttack.DAMAGE)
                .checked(JudgmentAttack::problem);
        add("cavalcade", Instrument.HORSES, CavalcadeAttack.Numbers.CODEC, CavalcadeAttack::new)
                .hurtsWith(CavalcadeAttack.DAMAGE);
    }

    /** An attack moves all of him, and two never share an instrument. */
    private static <S> AttackKind<S> add(
            String name,
            Instrument instrument,
            Codec<S> settings,
            Function<Attack.Start<S>, Attack<S>> body) {
        return AttackKinds.register(
                new AttackKind<>(SlopBosses.id("bula/" + name), settings, body)
                        .reserves(AttackKind.BODY, instrument.id()));
    }
}
