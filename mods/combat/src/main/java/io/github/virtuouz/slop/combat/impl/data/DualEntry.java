package io.github.virtuouz.slop.combat.impl.data;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.named;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.api.DualStyle;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * A style for some pairs: {@code data/<pack>/slop_combat/dual/<name>.json}. Its {@code main} and
 * {@code off} each name items, tags or a moveset.
 */
public record DualEntry(Side main, Side off, int priority, DualStyle style) {
    /** What one hand has to hold. */
    public record Side(
            Optional<List<WeaponEntry.ItemRef>> items, Optional<ResourceLocation> moveset) {
        public static final Codec<Side> CODEC =
                DataCodecs.strict(
                                RecordCodecBuilder.<Side>mapCodec(i ->
                                        i.group(
                                                        named("items", WeaponEntry.ITEMS)
                                                                .optionalFieldOf("items")
                                                                .forGetter(Side::items),
                                                        named("moveset", ResourceLocation.CODEC)
                                                                .optionalFieldOf("moveset")
                                                                .forGetter(Side::moveset))
                                                .apply(i, Side::new)))
                        .codec()
                        .validate(side ->
                                side.items.isPresent() != side.moveset.isPresent()
                                        ? DataResult.success(side)
                                        : DataResult.error(
                                                () -> "needs either \"items\" or \"moveset\""));

        /**
         * How exactly it names what is held: 2 by item, 1 by tag, 0 by moveset, or -1 for another
         * weapon.
         */
        public int match(
                ResourceLocation item, Predicate<ResourceLocation> inTag, ResourceLocation held) {
            if (moveset.isPresent()) {
                return moveset.get().equals(held) ? 0 : -1;
            }
            return items.orElseThrow().stream()
                    .filter(ref -> ref.tag() ? inTag.test(ref.id()) : ref.id().equals(item))
                    .mapToInt(ref -> ref.tag() ? 1 : 2)
                    .max()
                    .orElse(-1);
        }
    }

    public static final Codec<DualEntry> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<DualEntry>mapCodec(i ->
                                    i.group(
                                                    named("main", Side.CODEC)
                                                            .fieldOf("main")
                                                            .forGetter(DualEntry::main),
                                                    named("off", Side.CODEC)
                                                            .fieldOf("off")
                                                            .forGetter(DualEntry::off),
                                                    Codec.INT
                                                            .optionalFieldOf("priority", 0)
                                                            .forGetter(DualEntry::priority),
                                                    DualStyle.FIELDS.forGetter(DualEntry::style))
                                            .apply(i, DualEntry::new)))
                    .codec();
}
