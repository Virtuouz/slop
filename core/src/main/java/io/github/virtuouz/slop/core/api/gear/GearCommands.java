package io.github.virtuouz.slop.core.api.gear;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** What the commands of all gear mods for operators have in common. */
public final class GearCommands {
    /** For the first argument of a {@code give} command. */
    public static final List<String> SUGGESTED =
            Stream.concat(
                            Arrays.stream(GearSource.values())
                                    // Nothing that is crafted is rolled this way.
                                    .filter(source -> source != GearSource.CRAFTED)
                                    .map(GearSource::getSerializedName),
                            Stream.of("100-150", "150-200"))
                    .toList();

    private GearCommands() {}

    /**
     * What is asked for with a source such as {@code boss}, or a score such as {@code 150} or
     * {@code 150-200}. Empty if the text is neither.
     */
    public static Optional<LootRequest> request(String from, Optional<ResourceLocation> type) {
        Optional<GearSource> source =
                Arrays.stream(GearSource.values())
                        .filter(found -> found != GearSource.CRAFTED)
                        .filter(found -> found.getSerializedName().equals(from))
                        .findFirst();
        Optional<ScoreRange> score = ScoreRange.parse(from);
        return source.isEmpty() && score.isEmpty()
                ? Optional.empty()
                : Optional.of(
                        new LootRequest(score, type, Optional.empty(), Optional.empty(), source));
    }

    /** Tells an operator the score of what is in their main hand. */
    public static int score(
            CommandSourceStack source,
            BiFunction<ItemStack, HolderLookup.Provider, OptionalDouble> scores)
            throws CommandSyntaxException {
        ItemStack held = source.getPlayerOrException().getMainHandItem();
        OptionalDouble score = scores.apply(held, source.registryAccess());
        if (score.isEmpty()) {
            source.sendFailure(Component.translatable("commands.slop_core.score.none"));
            return 0;
        }
        long rounded = Math.round(score.getAsDouble());
        source.sendSuccess(
                () ->
                        Component.translatable(
                                "commands.slop_core.score", held.getDisplayName(), rounded),
                false);
        return (int) rounded;
    }
}
