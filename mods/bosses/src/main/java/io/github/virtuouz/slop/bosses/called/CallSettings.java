package io.github.virtuouz.slop.bosses.called;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

/**
 * The numbers of an attack that calls creatures.
 *
 * @param animation the boss plays it while it calls, or empty
 * @param castSeconds how long it calls before anything appears
 * @param creatures how many of each come in a wave, for one player
 * @param warnSeconds how long the portal takes to open, or a mark shows on the ground before a
 *     creature comes out of it
 * @param nearest of a portal and of what comes out of the ground: from the boss. Of what comes
 *     around the players: from them
 * @param mostSources it isn't used while the boss has so many calls going on
 * @param restSeconds nor for so long after the last of them is over
 * @param staysInNextLife for a boss with several lives; otherwise all of it is gone with the first
 */
public record CallSettings(
        String animation,
        double castSeconds,
        Map<ResourceLocation, Integer> creatures,
        From from,
        double warnSeconds,
        double nearest,
        double farthest,
        Portal portal,
        Waves waves,
        int mostSources,
        double restSeconds,
        boolean staysInNextLife) {

    /** Where they come from. */
    public enum From implements StringRepresentable {
        /** A portal between boss and players, which they can destroy. */
        PORTAL("portal"),
        /** Out of the ground around the boss. */
        GROUND("ground"),
        /** Out of the ground around each player. */
        AROUND_PLAYERS("around_players");

        static final Codec<From> CODEC = StringRepresentable.fromEnum(From::values);

        private final String name;

        From(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * @param healthPerPlayer percent more for each player after the first
     * @param rim the color of its outline
     * @param takesThemAlong its creatures are gone when it is destroyed
     */
    public record Portal(
            double health,
            double healthPerPlayer,
            float width,
            float height,
            int rim,
            boolean takesThemAlong) {
        static final Portal USUAL = new Portal(60, 50, 2.4F, 3, 0xff6a1e, true);
        static final Codec<Portal> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Moves.number("health", 1, 1024, USUAL.health)
                                                .forGetter(Portal::health),
                                        Moves.number(
                                                        "health_per_player",
                                                        0,
                                                        1000,
                                                        USUAL.healthPerPlayer)
                                                .forGetter(Portal::healthPerPlayer),
                                        Settings.setting("width", CreatureType.SIZE, USUAL.width)
                                                .forGetter(Portal::width),
                                        Settings.setting("height", CreatureType.SIZE, USUAL.height)
                                                .forGetter(Portal::height),
                                        Settings.setting("rim", CreatureType.COLOR, USUAL.rim)
                                                .forGetter(Portal::rim),
                                        Settings.setting(
                                                        "takes_them_along",
                                                        Codec.BOOL,
                                                        USUAL.takesThemAlong)
                                                .forGetter(Portal::takesThemAlong))
                                .apply(i, Portal::new));
    }

    /**
     * How they grow is told in percent, of the first wave for a single player.
     *
     * @param count how many waves, or 0 for as long as the portal stands
     * @param seconds from one to the next
     * @param perPlayer percent more for each player after the first
     * @param perWave percent more with each wave
     * @param atOnce how many of this call live at once. What is over that doesn't come
     * @param atOncePerPlayer and so many more for each player after the first
     */
    public record Waves(
            int count,
            double seconds,
            double perPlayer,
            double perWave,
            int atOnce,
            int atOncePerPlayer) {
        static final Waves USUAL = new Waves(0, 6, 60, 0, 8, 4);
        static final Codec<Waves> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        whole("count", 0, 100, USUAL.count).forGetter(Waves::count),
                                        Moves.number("seconds", 0.5, 600, USUAL.seconds)
                                                .forGetter(Waves::seconds),
                                        Moves.number("per_player", 0, 1000, USUAL.perPlayer)
                                                .forGetter(Waves::perPlayer),
                                        Moves.number("per_wave", 0, 1000, USUAL.perWave)
                                                .forGetter(Waves::perWave),
                                        whole("at_once", 1, Calls.MOST, USUAL.atOnce)
                                                .forGetter(Waves::atOnce),
                                        whole(
                                                        "at_once_per_player",
                                                        0,
                                                        Calls.MOST,
                                                        USUAL.atOncePerPlayer)
                                                .forGetter(Waves::atOncePerPlayer))
                                .apply(i, Waves::new));

        /**
         * How many of a kind come in a wave.
         *
         * @param usual of the first wave, for one player
         * @param wave from 0
         */
        int size(int usual, int wave, int players) {
            double size =
                    usual
                            * (1 + perPlayer / 100 * Math.max(0, players - 1))
                            * (1 + perWave / 100 * wave);
            return (int) Math.min(Calls.MOST, Math.round(size));
        }

        /** How many of this call may live at once. */
        int room(int players) {
            return Math.min(Calls.MOST, atOnce + atOncePerPlayer * Math.max(0, players - 1));
        }
    }

    static final Codec<CallSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("animation", Codec.STRING, "")
                                            .forGetter(CallSettings::animation),
                                    Moves.number("cast_seconds", 0, 20, 1)
                                            .forGetter(CallSettings::castSeconds),
                                    Settings.setting(
                                                    "creatures",
                                                    Codec.unboundedMap(
                                                            ResourceLocation.CODEC,
                                                            Codec.intRange(0, Calls.MOST)),
                                                    Map.of())
                                            .forGetter(CallSettings::creatures),
                                    Settings.setting("from", From.CODEC, From.PORTAL)
                                            .forGetter(CallSettings::from),
                                    Moves.number("warn_seconds", 0, 20, 2)
                                            .forGetter(CallSettings::warnSeconds),
                                    Moves.number("nearest", 0, 64, 6)
                                            .forGetter(CallSettings::nearest),
                                    Moves.number("farthest", 0, 64, 12)
                                            .forGetter(CallSettings::farthest),
                                    Settings.setting("portal", Portal.CODEC, Portal.USUAL)
                                            .forGetter(CallSettings::portal),
                                    Settings.setting("waves", Waves.CODEC, Waves.USUAL)
                                            .forGetter(CallSettings::waves),
                                    whole("most_sources", 1, 8, 1)
                                            .forGetter(CallSettings::mostSources),
                                    Moves.number("rest_seconds", 0, 600, 20)
                                            .forGetter(CallSettings::restSeconds),
                                    Settings.setting("stays_in_next_life", Codec.BOOL, false)
                                            .forGetter(CallSettings::staysInNextLife))
                            .apply(i, CallSettings::new));

    private static MapCodec<Integer> whole(String name, int min, int max, int usual) {
        return Settings.setting(name, Codec.intRange(min, max), usual);
    }

    /** What is wrong with numbers that are each fine by themselves, or null. */
    @Nullable
    String problem() {
        if (creatures.values().stream().noneMatch(count -> count > 0)) {
            return "creatures names none";
        }
        if (nearest > farthest) {
            return "nearest is more than farthest";
        }
        if (from != From.PORTAL && waves.count == 0) {
            return "without a portal somebody could destroy, waves.count can't be 0";
        }
        return null;
    }
}
