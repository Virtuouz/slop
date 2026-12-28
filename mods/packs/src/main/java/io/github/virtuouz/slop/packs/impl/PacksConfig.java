package io.github.virtuouz.slop.packs.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;

/**
 * {@code config/slop_packs.json}.
 *
 * @param rows of slots in each pack
 * @param smallPercent how large a pack is drawn whose wearer wants it small
 */
public record PacksConfig(Rows rows, int smallPercent) {
    /** As many as fit into the window. */
    public static final int MOST_ROWS = 6;

    public static final PacksConfig DEFAULT = new PacksConfig(new Rows(1, 2, 3, 4, 5, 6), 55);

    public static final Codec<PacksConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("rows", Rows.CODEC, DEFAULT.rows)
                                            .forGetter(PacksConfig::rows),
                                    Settings.setting(
                                                    "small_percent",
                                                    Codec.intRange(10, 100),
                                                    DEFAULT.smallPercent)
                                            .forGetter(PacksConfig::smallPercent))
                            .apply(i, PacksConfig::new));

    /** A setting for each pack. */
    public record Rows(int leather, int copper, int iron, int steel, int diamond, int netherite) {
        static final Codec<Rows> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        row("leather", 1).forGetter(Rows::leather),
                                        row("copper", 2).forGetter(Rows::copper),
                                        row("iron", 3).forGetter(Rows::iron),
                                        row("steel", 4).forGetter(Rows::steel),
                                        row("diamond", 5).forGetter(Rows::diamond),
                                        row("netherite", 6).forGetter(Rows::netherite))
                                .apply(i, Rows::new));

        private static MapCodec<Integer> row(String name, int rows) {
            return Settings.setting(name, Codec.intRange(1, MOST_ROWS), rows);
        }

        public int of(PackKind kind) {
            return all().get(kind.ordinal());
        }

        List<Integer> all() {
            return List.of(leather, copper, iron, steel, diamond, netherite);
        }
    }
}
