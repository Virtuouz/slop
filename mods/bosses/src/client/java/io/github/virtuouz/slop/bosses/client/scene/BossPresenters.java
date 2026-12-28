package io.github.virtuouz.slop.bosses.client.scene;

import io.github.virtuouz.slop.bosses.client.Shake;
import io.github.virtuouz.slop.bosses.scene.step.ShakeStep;
import io.github.virtuouz.slop.core.api.scene.step.TitleStep;
import io.github.virtuouz.slop.core.client.scene.ClientScene;
import io.github.virtuouz.slop.core.client.scene.ClientScenes;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

public final class BossPresenters {
    private BossPresenters() {}

    public static void register() {
        ClientScenes.present(ShakeStep.class, BossPresenters::shake);
        if (FabricLoader.getInstance().isModLoaded("slop_titles")) {
            ClientScenes.present(TitleStep.class, new SlopTitlesSupport());
        }
    }

    private static void shake(ClientScene scene, ShakeStep step, int late) {
        var player = Minecraft.getInstance().player;
        int left = step.duration() - late;
        if (player == null || left <= 0) {
            return;
        }
        float near = (float) (1 - player.position().distanceTo(scene.origin()) / scene.radius());
        if (near > 0) {
            Shake.start(step.strength() * near, left);
        }
    }
}
