package io.github.virtuouz.slop.core.api.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gate.Gates;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.api.scene.StepContext;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;

/**
 * Places an entity, as a command would summon it. It waits until the place is loaded.
 *
 * @param name what later steps call it
 * @param offset from the scene's origin, in blocks
 */
public record PlaceEntityStep(
        EntityType<?> entity, String name, Vec3 offset, float yaw, StepContext.Keep keep)
        implements SceneStep {
    private static final Codec<StepContext.Keep> KEEP =
            Codec.STRING.comapFlatMap(
                    word -> {
                        for (StepContext.Keep keep : StepContext.Keep.values()) {
                            if (keep.name().toLowerCase(Locale.ROOT).equals(word)) {
                                return com.mojang.serialization.DataResult.success(keep);
                            }
                        }
                        return com.mojang.serialization.DataResult.error(
                                () -> "keep is always, finished or never, not " + word);
                    },
                    keep -> keep.name().toLowerCase(Locale.ROOT));

    static final ResourceLocation TYPE = Scenes.id("place_entity");
    static final MapCodec<PlaceEntityStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    BuiltInRegistries.ENTITY_TYPE
                                            .byNameCodec()
                                            .fieldOf("entity")
                                            .forGetter(PlaceEntityStep::entity),
                                    Codec.STRING.fieldOf("name").forGetter(PlaceEntityStep::name),
                                    Vec3.CODEC
                                            .optionalFieldOf("offset", Vec3.ZERO)
                                            .forGetter(PlaceEntityStep::offset),
                                    Codec.FLOAT
                                            .optionalFieldOf("yaw", 0F)
                                            .forGetter(PlaceEntityStep::yaw),
                                    KEEP.optionalFieldOf("keep", StepContext.Keep.ALWAYS)
                                            .forGetter(PlaceEntityStep::keep))
                            .apply(i, PlaceEntityStep::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public boolean mayHold() {
        return true;
    }

    @Override
    public Optional<ResourceLocation> gate() {
        return Optional.of(Gates.spawnGate(entity));
    }

    @Override
    public boolean run(StepContext context) {
        var level = context.level();
        Vec3 at = context.origin().add(offset);
        if (!level.isPositionEntityTicking(BlockPos.containing(at))) {
            return false;
        }
        Entity placed = entity.create(level);
        if (placed == null) {
            throw new IllegalStateException("can't create " + EntityType.getKey(entity));
        }
        placed.moveTo(at.x, at.y, at.z, yaw, 0);
        placed.setYHeadRot(yaw);
        placed.setYBodyRot(yaw);
        if (placed instanceof Mob mob) {
            mob.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(placed.blockPosition()),
                    MobSpawnType.EVENT,
                    null);
        }
        if (level.addFreshEntity(placed)) {
            context.place(name, placed, keep);
        }
        return true;
    }

    @Override
    public Optional<String> problem(Set<String> placed) {
        return placed.add(name)
                ? Optional.empty()
                : Optional.of("the name \"" + name + "\" is used twice");
    }
}
