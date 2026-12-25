package io.github.virtuouz.slop.bosses.possession;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.TextColor;

/**
 * How one caster holds a body: how long, how it fights and in which color it shows. A data pack
 * file {@code data/<namespace>/possession/<name>.json}.
 *
 * @param seconds how long it lasts
 * @param protectionSeconds how long afterwards the player can't be possessed again
 * @param companyRadius somebody free has to be this near, or nobody is possessed
 * @param huntRadius how far the body looks for someone to attack
 * @param speed its walking speed, where 1 is the player's own walk
 * @param reach how far its blow goes, in blocks
 * @param arc how wide its blow is, in degrees
 * @param windupTicks how long the weapon is raised before the blow
 * @param lockTicks for so long at the end of that it no longer turns, so the blow can be dodged
 * @param restTicks at least so long after a blow before it raises the weapon again
 * @param damage a factor on the weapon's damage
 * @param color what the eyes and strings glow in, as {@code 0xRRGGBB}
 */
public record PossessionType(
        double seconds,
        double protectionSeconds,
        double companyRadius,
        double huntRadius,
        double speed,
        double reach,
        double arc,
        int windupTicks,
        int lockTicks,
        int restTicks,
        double damage,
        int color) {

    public static final PossessionType DEFAULT =
            new PossessionType(8, 20, 32, 24, 1, 3, 100, 14, 6, 10, 1, 0x6FE0B0);

    private static final Codec<Double> NOT_NEGATIVE = Codec.doubleRange(0, 3600);

    public static final Codec<PossessionType> CODEC =
            RecordCodecBuilder.create(type ->
                    type.group(
                                    Codec.doubleRange(0.05, 600)
                                            .optionalFieldOf("seconds", DEFAULT.seconds)
                                            .forGetter(PossessionType::seconds),
                                    NOT_NEGATIVE
                                            .optionalFieldOf(
                                                    "protection_seconds", DEFAULT.protectionSeconds)
                                            .forGetter(PossessionType::protectionSeconds),
                                    NOT_NEGATIVE
                                            .optionalFieldOf(
                                                    "company_radius", DEFAULT.companyRadius)
                                            .forGetter(PossessionType::companyRadius),
                                    NOT_NEGATIVE
                                            .optionalFieldOf("hunt_radius", DEFAULT.huntRadius)
                                            .forGetter(PossessionType::huntRadius),
                                    Codec.doubleRange(0, 3)
                                            .optionalFieldOf("speed", DEFAULT.speed)
                                            .forGetter(PossessionType::speed),
                                    Codec.doubleRange(1, 16)
                                            .optionalFieldOf("reach", DEFAULT.reach)
                                            .forGetter(PossessionType::reach),
                                    Codec.doubleRange(1, 360)
                                            .optionalFieldOf("arc", DEFAULT.arc)
                                            .forGetter(PossessionType::arc),
                                    Codec.intRange(1, 200)
                                            .optionalFieldOf("windup_ticks", DEFAULT.windupTicks)
                                            .forGetter(PossessionType::windupTicks),
                                    Codec.intRange(0, 200)
                                            .optionalFieldOf("lock_ticks", DEFAULT.lockTicks)
                                            .forGetter(PossessionType::lockTicks),
                                    Codec.intRange(0, 200)
                                            .optionalFieldOf("rest_ticks", DEFAULT.restTicks)
                                            .forGetter(PossessionType::restTicks),
                                    Codec.doubleRange(0, 10)
                                            .optionalFieldOf("damage", DEFAULT.damage)
                                            .forGetter(PossessionType::damage),
                                    TextColor.CODEC
                                            .xmap(TextColor::getValue, TextColor::fromRgb)
                                            .optionalFieldOf("color", DEFAULT.color)
                                            .forGetter(PossessionType::color))
                            .apply(type, PossessionType::new));

    /** The same, lasting another time. */
    public PossessionType withSeconds(double seconds) {
        return new PossessionType(
                seconds,
                protectionSeconds,
                companyRadius,
                huntRadius,
                speed,
                reach,
                arc,
                windupTicks,
                lockTicks,
                restTicks,
                damage,
                color);
    }

    /** The same, in a caster's own color. */
    public PossessionType withColor(int color) {
        return new PossessionType(
                seconds,
                protectionSeconds,
                companyRadius,
                huntRadius,
                speed,
                reach,
                arc,
                windupTicks,
                lockTicks,
                restTicks,
                damage,
                color);
    }

    int ticks() {
        return (int) Math.max(1, Math.round(seconds * 20));
    }
}
