package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/**
 * A {@code loot_theme} file: what things of one use have in them, such as those of a kitchen.
 *
 * @param table the loot table of a chest
 * @param small that of a barrel and everything else that isn't a chest; without one, the chest's
 */
public record LootTheme(String table, Optional<String> small) {
    public static final Codec<LootTheme> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(Fields.ID, "table")
                                                    .forGetter(LootTheme::table),
                                            Fields.named(Fields.ID, "small")
                                                    .optionalFieldOf("small")
                                                    .forGetter(LootTheme::small))
                                    .apply(instance, LootTheme::new)));

    public String of(boolean chest) {
        return chest ? table : small.orElse(table);
    }
}
