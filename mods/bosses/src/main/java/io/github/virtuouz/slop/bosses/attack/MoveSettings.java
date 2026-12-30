package io.github.virtuouz.slop.bosses.attack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The numbers of a {@link MoveAttack}.
 *
 * @param damage of a blow whose factor in the move's file is 1
 * @param strokes one after the other without a gap, each for a player of its own if need be
 */
public record MoveSettings(double damage, List<Stroke> strokes) {
    static final Codec<MoveSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("damage", Codec.doubleRange(0, 1000), 10.0)
                                            .forGetter(MoveSettings::damage),
                                    Settings.setting(
                                                    "strokes",
                                                    Stroke.CODEC.listOf(),
                                                    List.<Stroke>of())
                                            .forGetter(MoveSettings::strokes))
                            .apply(i, MoveSettings::new));

    /** Whom a stroke is for. It is settled as the stroke begins, and stays so. */
    public enum Aim implements StringRepresentable {
        /** Whom the attack was chosen for. */
        TARGET("target"),
        /** Whoever was left alone for longest, but for the one of the stroke before. */
        NEGLECTED("neglected"),
        FARTHEST("farthest"),
        /** Whoever stands farthest round the boss from the one of the stroke before. */
        OPPOSITE("opposite");

        static final Codec<Aim> CODEC = StringRepresentable.fromEnum(Aim::values);

        private final String name;

        Aim(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * One move of the combat engine.
     *
     * @param move its file, in {@code slop_combat/graph}
     * @param advance forward travel of the stroke after its entry
     * @param up how high above its footing it can hit a standing opponent
     * @param stands how many degrees it stands turned at the end against the way its blows went,
     *     clockwise from above
     * @param stuckFrom from which of its ticks on the weapon is stuck, and {@code stuckTo} until
     *     when, or both 0. Attacks {@code during} this one can come then
     * @param threatens whoever is so near when a blow falls doesn't count as left alone
     * @param once groups of blows that count as one: whoever is met by one of them is safe from the
     *     others
     * @param pulls blows that take whom they meet along
     * @param frees what a hit does while the weapon is stuck, or empty
     * @param plain what it does without Slop Combat
     */
    public record Stroke(
            ResourceLocation move,
            Aim aim,
            Way way,
            double advance,
            double up,
            double stands,
            int stuckFrom,
            int stuckTo,
            double threatens,
            List<List<String>> once,
            List<Pull> pulls,
            Optional<Frees> frees,
            Plain plain) {
        static final Codec<Stroke> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "move",
                                                        ResourceLocation.CODEC,
                                                        SlopBosses.id("none"))
                                                .forGetter(Stroke::move),
                                        Settings.setting("aim", Aim.CODEC, Aim.TARGET)
                                                .forGetter(Stroke::aim),
                                        Settings.setting("way", Way.CODEC, Way.USUAL)
                                                .forGetter(Stroke::way),
                                        Settings.setting("advance", Codec.doubleRange(0, 64), 0.0)
                                                .forGetter(Stroke::advance),
                                        Settings.setting("up", Codec.doubleRange(0, 32), 1.25)
                                                .forGetter(Stroke::up),
                                        Settings.setting(
                                                        "stands", Codec.doubleRange(-180, 180), 0.0)
                                                .forGetter(Stroke::stands),
                                        Settings.setting("stuck_from", Codec.intRange(0, 400), 0)
                                                .forGetter(Stroke::stuckFrom),
                                        Settings.setting("stuck_to", Codec.intRange(0, 400), 0)
                                                .forGetter(Stroke::stuckTo),
                                        Settings.setting("threatens", Codec.doubleRange(0, 64), 0.0)
                                                .forGetter(Stroke::threatens),
                                        Settings.setting(
                                                        "once",
                                                        Codec.STRING.listOf().listOf(),
                                                        List.<List<String>>of())
                                                .forGetter(Stroke::once),
                                        Settings.setting(
                                                        "pulls",
                                                        Pull.CODEC.listOf(),
                                                        List.<Pull>of())
                                                .forGetter(Stroke::pulls),
                                        Frees.CODEC
                                                .optionalFieldOf("frees")
                                                .forGetter(Stroke::frees),
                                        Settings.setting("plain", Plain.CODEC, Plain.USUAL)
                                                .forGetter(Stroke::plain))
                                .apply(i, Stroke::new));
    }

    /**
     * A blow that hooks whoever it meets and takes them along, over the floor and never through a
     * wall.
     *
     * @param ahead where to: so many blocks before the boss, and {@code aside} to its left
     * @param until the stroke's tick by which they are there
     * @param speed how many blocks a tick at most
     */
    public record Pull(String blow, double ahead, double aside, int until, double speed) {
        static final Codec<Pull> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting("blow", Codec.STRING, "hook")
                                                .forGetter(Pull::blow),
                                        Settings.setting("ahead", Codec.doubleRange(0, 16), 2.0)
                                                .forGetter(Pull::ahead),
                                        Settings.setting("aside", Codec.doubleRange(-16, 16), 0.0)
                                                .forGetter(Pull::aside),
                                        Settings.setting("until", Codec.intRange(0, 400), 20)
                                                .forGetter(Pull::until),
                                        Settings.setting("speed", Codec.doubleRange(0, 2), 0.8)
                                                .forGetter(Pull::speed))
                                .apply(i, Pull::new));
    }

    /**
     * Whoever hits this part of the boss while its weapon is stuck keeps attacks of a sort away for
     * a while, which counts from when the weapon is free again.
     */
    public record Frees(String part, String sort, double seconds) {
        static final Codec<Frees> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting("part", Codec.STRING, "")
                                                .forGetter(Frees::part),
                                        Settings.setting("sort", Codec.STRING, "")
                                                .forGetter(Frees::sort),
                                        Settings.setting("seconds", Codec.doubleRange(0, 600), 6.0)
                                                .forGetter(Frees::seconds))
                                .apply(i, Frees::new));
    }

    /**
     * How the boss gets from what it did into the stroke.
     *
     * @param ticks how long it takes at least
     * @param turnMost how many degrees it turns at most; if they stand further round, the stroke
     *     doesn't begin
     * @param turnSpeed how many degrees it turns in a tick at most
     * @param distance how far from them it would like to stand
     * @param forward how many blocks it steps nearer at most, and {@code back} how many away
     */
    public record Way(
            double ticks,
            double turnMost,
            double turnSpeed,
            double distance,
            double forward,
            double back) {
        static final Way USUAL = new Way(4, 180, 30, 3, 0, 0);
        static final Codec<Way> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "ticks",
                                                        Codec.doubleRange(0, 40),
                                                        USUAL.ticks)
                                                .forGetter(Way::ticks),
                                        Settings.setting(
                                                        "turn_most",
                                                        Codec.doubleRange(0, 180),
                                                        USUAL.turnMost)
                                                .forGetter(Way::turnMost),
                                        Settings.setting(
                                                        "turn_speed",
                                                        Codec.doubleRange(1, 180),
                                                        USUAL.turnSpeed)
                                                .forGetter(Way::turnSpeed),
                                        Settings.setting(
                                                        "distance",
                                                        Codec.doubleRange(0, 64),
                                                        USUAL.distance)
                                                .forGetter(Way::distance),
                                        Settings.setting(
                                                        "forward",
                                                        Codec.doubleRange(0, 8),
                                                        USUAL.forward)
                                                .forGetter(Way::forward),
                                        Settings.setting(
                                                        "back", Codec.doubleRange(0, 8), USUAL.back)
                                                .forGetter(Way::back))
                                .apply(i, Way::new));

        /**
         * From where the boss stands and faces to somebody.
         *
         * @param stands how much further round its body stands than it faces
         * @return null if they are too far round
         */
        @Nullable
        MoveDriver.Entry to(Vec3 boss, float yaw, double stands, Vec3 them) {
            double x = them.x - boss.x;
            double z = them.z - boss.z;
            double away = Math.sqrt(x * x + z * z);
            // Of somebody right above it, no way is the right one.
            double turn =
                    away < 1.0E-3
                            ? 0
                            : Mth.wrapDegrees(Mth.atan2(z, x) * Mth.RAD_TO_DEG - 90 - yaw - stands);
            if (Math.abs(turn) > turnMost) {
                return null;
            }
            double step = Math.clamp(away - distance, -back, forward);
            double least = Math.max(ticks, Math.abs(turn) / turnSpeed);
            return new MoveDriver.Entry(
                    turn + stands, step, step == 0 ? least : Math.max(1, least));
        }
    }

    /**
     * A simple attack in place of the move: the boss faces them, plays a clip and strikes at
     * everybody before it.
     *
     * @param clip an animation of its model, or empty
     * @param ticks how long it takes
     * @param hits when it strikes
     * @param reach in blocks from its middle
     * @param degrees how much of the circle about it is hit, half to each side
     */
    public record Plain(String clip, int ticks, List<Integer> hits, double reach, double degrees) {
        static final Plain USUAL = new Plain("", 40, List.of(20), 4, 120);
        static final Codec<Plain> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting("clip", Codec.STRING, USUAL.clip)
                                                .forGetter(Plain::clip),
                                        Settings.setting(
                                                        "ticks",
                                                        Codec.intRange(1, 400),
                                                        USUAL.ticks)
                                                .forGetter(Plain::ticks),
                                        Settings.setting(
                                                        "hits",
                                                        Codec.intRange(1, 400).listOf(),
                                                        USUAL.hits)
                                                .forGetter(Plain::hits),
                                        Settings.setting(
                                                        "reach",
                                                        Codec.doubleRange(0, 64),
                                                        USUAL.reach)
                                                .forGetter(Plain::reach),
                                        Settings.setting(
                                                        "degrees",
                                                        Codec.doubleRange(0, 360),
                                                        USUAL.degrees)
                                                .forGetter(Plain::degrees))
                                .apply(i, Plain::new));

        boolean meets(Vec3 boss, float yaw, Vec3 them) {
            Vec3 way = them.subtract(boss).multiply(1, 0, 1);
            if (way.length() > reach) {
                return false;
            }
            double off = Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG - 90 - yaw;
            return way.length() < 1.0E-3 || Math.abs(Mth.wrapDegrees(off)) <= degrees / 2;
        }
    }

    @Nullable
    String problem() {
        if (strokes.isEmpty()) {
            return "strokes is empty";
        }
        for (Stroke stroke : strokes) {
            if (stroke.stuckFrom > stroke.stuckTo) {
                return "stuck_from is after stuck_to";
            }
            if (stroke.frees.isPresent() && stroke.stuckTo == 0) {
                return "frees needs stuck_from and stuck_to";
            }
            for (int hit : stroke.plain.hits) {
                if (hit > stroke.plain.ticks) {
                    return "plain.hits has " + hit + ", but it is over after " + stroke.plain.ticks;
                }
            }
        }
        return null;
    }
}
