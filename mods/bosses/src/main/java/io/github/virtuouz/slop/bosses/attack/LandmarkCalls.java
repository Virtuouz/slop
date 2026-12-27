package io.github.virtuouz.slop.bosses.attack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** Every {@link LandmarkCall} there is. */
public final class LandmarkCalls {
    private static final Map<ResourceLocation, LandmarkCall<?>> ALL = new ConcurrentHashMap<>();

    /**
     * @param hold how long the boss doesn't choose an attack meanwhile, in seconds
     */
    private record Scene(ResourceLocation scene, double hold) {
        static final Codec<Scene> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC
                                                .fieldOf("scene")
                                                .forGetter(Scene::scene),
                                        Settings.setting(
                                                        "hold_seconds",
                                                        Codec.doubleRange(0, 600),
                                                        0.0)
                                                .forGetter(Scene::hold))
                                .apply(i, Scene::new));
    }

    static {
        register(new LandmarkCall<>(SlopBosses.id("scene"), Scene.CODEC, LandmarkCalls::play));
    }

    private LandmarkCalls() {}

    /** While the mod starts, before any file is read. */
    public static <S> LandmarkCall<S> register(LandmarkCall<S> call) {
        if (ALL.putIfAbsent(call.id(), call) != null) {
            throw new IllegalStateException(call.id() + " is registered twice");
        }
        return call;
    }

    @Nullable
    public static LandmarkCall<?> get(ResourceLocation id) {
        return ALL.get(id);
    }

    private static boolean play(Attacks attacks, Scene settings) {
        if (!Scenes.definitions().containsKey(settings.scene())) {
            SlopBosses.LOGGER.error("A boss's landmark has no scene {}", settings.scene());
            // It wouldn't be there the next time either.
            return true;
        }
        Boss boss = attacks.boss();
        boolean plays =
                Scenes.play((ServerLevel) boss.level(), settings.scene(), boss.position())
                        .isPresent();
        if (plays) {
            attacks.rest((int) Math.round(settings.hold() * 20));
        }
        return plays;
    }
}
