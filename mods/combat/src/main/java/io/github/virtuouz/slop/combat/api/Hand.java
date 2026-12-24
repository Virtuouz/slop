package io.github.virtuouz.slop.combat.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Locale;

/** Which hand of a pair of weapons an attack is struck with. */
public enum Hand {
    MAIN,
    OFF,
    BOTH;

    public static final Codec<Hand> CODEC =
            Codec.STRING.comapFlatMap(
                    text ->
                            switch (text) {
                                case "main" -> DataResult.success(MAIN);
                                case "off" -> DataResult.success(OFF);
                                case "both" -> DataResult.success(BOTH);
                                default ->
                                        DataResult.error(() ->
                                                "must be main, off or both, got \"" + text + "\"");
                            },
                    hand -> hand.name().toLowerCase(Locale.ROOT));

    /** The part of an attack's damage that this hand does when {@code struck} strikes. */
    public double share(Hand struck) {
        return struck == this ? 1 : struck == BOTH ? 0.5 : 0;
    }
}
