package io.github.virtuouz.slop.occupations.client.body;

import io.github.virtuouz.slop.occupations.client.clip.Clips;
import io.github.virtuouz.slop.occupations.impl.LookSettings;
import io.github.virtuouz.slop.occupations.impl.Occupied;
import java.util.Optional;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/** Which mobs are drawn with a body of ours. All others stay as the game has them. */
public final class Workers {
    private static Looks looks = Looks.none();
    @Nullable private static WorkerRenderer renderer;

    private Workers() {}

    /** With the resources: all that was read or measured before is forgotten. */
    public static void reload(EntityRendererProvider.Context context) {
        looks = Looks.read(context.getResourceManager());
        Clips.reload(context.getResourceManager());
        renderer = new WorkerRenderer(context);
    }

    @Nullable
    public static EntityRenderer<?> renderer(Entity entity) {
        return entity instanceof Mob mob && !mob.isBaby() && find(mob).isPresent()
                ? renderer
                : null;
    }

    private static Optional<Looks.Look> find(Mob mob) {
        Optional<ResourceLocation> occupation = Occupied.of(mob);
        return occupation.isEmpty()
                ? Optional.empty()
                : looks.of(
                        EntityType.getKey(mob.getType()),
                        occupation.get(),
                        LookSettings.shown().rare(mob.getUUID()));
    }

    /** Of a mob that {@link #renderer} said yes to. */
    static Looks.Look look(Mob mob) {
        return find(mob).orElseThrow();
    }
}
