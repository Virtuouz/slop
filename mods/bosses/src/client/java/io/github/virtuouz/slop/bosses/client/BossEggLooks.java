package io.github.virtuouz.slop.bosses.client;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.egg.BossEggItem;
import io.github.virtuouz.slop.bosses.egg.BossEggs;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/** All boss eggs share one model, in each boss's colors, so a new boss needs no files for his. */
final class BossEggLooks {
    private BossEggLooks() {}

    static void register() {
        Set<ResourceLocation> models =
                BossEggs.all().stream()
                        .map(egg -> BossEggs.id(egg.kind()).withPrefix("item/"))
                        .collect(Collectors.toSet());
        ResourceLocation shared = SlopBosses.id("item/boss_spawn_egg");
        ModelLoadingPlugin.register(context ->
                context.resolveModel()
                        .register(wanted ->
                                models.contains(wanted.id())
                                        ? wanted.getOrLoadModel(shared)
                                        : null));
        ColorProviderRegistry.ITEM.register(
                (stack, layer) -> {
                    BossKind.Egg egg = ((BossEggItem) stack.getItem()).kind().egg();
                    int color =
                            switch (layer) {
                                case 0 -> egg.shell();
                                case 1 -> egg.spots();
                                default -> 0xffffff; // the mark is drawn in color
                            };
                    return FastColor.ARGB32.opaque(color);
                },
                BossEggs.all().toArray(BossEggItem[]::new));
    }
}
