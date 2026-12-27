package io.github.virtuouz.slop.core.api.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.scene.SceneTrigger;
import io.github.virtuouz.slop.core.api.scene.SceneTriggers;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The fight against the Ender Dragon has ended. The scene plays in the middle of the island, on top
 * of what stands there.
 *
 * @param firstOnly only after the first dragon of the world
 */
public record DragonFightEnded(boolean firstOnly) implements SceneTrigger {
    public static final ResourceLocation TYPE = Scenes.id("dragon_fight_ended");
    public static final MapCodec<DragonFightEnded> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    Codec.BOOL
                                            .optionalFieldOf("first_only", true)
                                            .forGetter(DragonFightEnded::firstOnly))
                            .apply(i, DragonFightEnded::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    public static void happened(ServerLevel level, BlockPos middle, boolean first) {
        if (Scenes.definitions().isEmpty()) {
            return;
        }
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, middle);
        SceneTriggers.fire(
                DragonFightEnded.class,
                trigger -> first || !trigger.firstOnly(),
                level,
                Vec3.atBottomCenterOf(top));
    }
}
