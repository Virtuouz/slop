package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.AttackKind;
import io.github.virtuouz.slop.bosses.attack.AttackKinds;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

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

    /** One of the dead; its stages are in {@link ProcessionAttack}. */
    public static final ResourceLocation SKULL = SlopBosses.id("bula/skull");

    /** One flower; its stages are in {@link GardenAttack}. */
    public static final ResourceLocation FLOWER = SlopBosses.id("bula/flower");

    /** The mark of a star, and its fall. */
    public static final ResourceLocation STAR = SlopBosses.id("bula/star");

    /** A star stuck in the ground. The gaze doesn't pass it. */
    public static final ResourceLocation FALLEN_STAR = SlopBosses.id("bula/fallen_star");

    /** The shadow of the hand. Once it is down, it is where the hand can be struck. */
    public static final ResourceLocation HAND = SlopBosses.id("bula/hand");

    /** A ring of ribbons, and the bonds; its stages are in {@link BindingAttack}. */
    public static final ResourceLocation RIBBONS = SlopBosses.id("bula/ribbons");

    /** From the cross to whom he is after; its stages are in {@link PossessionAttack}. */
    public static final ResourceLocation STRINGS = SlopBosses.id("bula/strings");

    // Where the cross is in the clip, in blocks at scale 1: to his right, up and ahead.
    private static final Vec3 CROSS = new Vec3(-4.8, 14.3, 0.9);

    private BulaAttacks() {}

    /** What a shot from afar is worth while he hovers, from his fight file. */
    public static double shotWorth(Boss boss) {
        return HandAttack.shotWorth(boss);
    }

    /** Where he holds the cross of the possession. */
    public static Vec3 cross(Boss boss, float partialTick) {
        float yaw = Mth.rotLerp(partialTick, boss.yBodyRotO, boss.yBodyRot);
        Vec3 ahead = Vec3.directionFromRotation(0, yaw);
        Vec3 at =
                ahead.scale(CROSS.z)
                        .add(-ahead.z * CROSS.x, CROSS.y, ahead.x * CROSS.x)
                        .scale(boss.getScale());
        return boss.getPosition(partialTick).add(at);
    }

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
        add("procession", Instrument.SKULLS, ProcessionAttack.Numbers.CODEC, ProcessionAttack::new)
                .hurtsWith(ProcessionAttack.DAMAGE);
        add("garden", Instrument.FLOWERS, GardenAttack.Numbers.CODEC, GardenAttack::new)
                .hurtsWith(GardenAttack.DAMAGE);
        add("firmament", Instrument.STARS, FirmamentAttack.Numbers.CODEC, FirmamentAttack::new)
                .hurtsWith(FirmamentAttack.DAMAGE);
        add("hand", Instrument.HANDS, HandAttack.Numbers.CODEC, HandAttack::new)
                .hurtsWith(HandAttack.DAMAGE);
        AttackKinds.register(
                new AttackKind<>(
                                SlopBosses.id("bula/peel"),
                                PeelAttack.Numbers.CODEC,
                                PeelAttack::new)
                        .when((boss, numbers) -> PeelAttack.isWhole(boss)));
        // Neither has an instrument: he does them with what is his own.
        AttackKinds.register(
                new AttackKind<>(
                        SlopBosses.id("bula/binding"),
                        BindingAttack.Numbers.CODEC,
                        BindingAttack::new));
        AttackKinds.register(
                new AttackKind<>(
                        SlopBosses.id("bula/possession"),
                        PossessionAttack.Numbers.CODEC,
                        PossessionAttack::new));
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
