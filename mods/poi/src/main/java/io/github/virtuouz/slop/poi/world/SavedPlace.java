package io.github.virtuouz.slop.poi.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.world.outside.Setting;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/**
 * Everything needed to build a place, as it is saved with the world. The style and history are
 * copied, so that a place is finished as it was started even if its data pack changes or goes.
 *
 * @param origin where the plan's (0, 0, 0), a block of the entrance's floor, is in the world
 */
public record SavedPlace(
        BlockPos origin, Plan plan, Style style, History history, Optional<Setting> setting) {
    /** Without anything measured: no path, no way down, and flat ground. */
    public SavedPlace(BlockPos origin, Plan plan, Style style, History history) {
        this(origin, plan, style, history, Optional.empty());
    }

    public static final Codec<SavedPlace> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    BlockPos.CODEC.fieldOf("origin").forGetter(SavedPlace::origin),
                                    Plan.CODEC.fieldOf("plan").forGetter(SavedPlace::plan),
                                    Style.CODEC.fieldOf("style").forGetter(SavedPlace::style),
                                    History.CODEC.fieldOf("history").forGetter(SavedPlace::history),
                                    Setting.CODEC
                                            .optionalFieldOf("setting")
                                            .forGetter(SavedPlace::setting))
                            .apply(instance, SavedPlace::new));
}
