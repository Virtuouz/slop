package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.event.EventActions;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

public final class TestEffects implements ModInitializer {
    static final Map<UUID, ServerBossEvent> SKY = new HashMap<>();
    static boolean installed = true;

    @Override
    public void onInitialize() {
        EventActions.register(
                ResourceLocation.parse("test:sky"),
                options -> {
                    if (!installed) throw new IllegalArgumentException("Missing test:sky");
                    return Sky::new;
                });
        EventActions.register(
                ResourceLocation.parse("test:fail"),
                options ->
                        () ->
                                new Sky() {
                                    @Override
                                    public void tick(EventActions.Context context) {
                                        throw new IllegalStateException("Broken action");
                                    }
                                });
    }

    private static class Sky implements EventActions.Action {
        private final ServerBossEvent bar =
                new ServerBossEvent(
                        Component.literal("Test"),
                        BossEvent.BossBarColor.WHITE,
                        BossEvent.BossBarOverlay.PROGRESS);
        private UUID owner;

        @Override
        public void open(EventActions.Context context, boolean resumed) {
            owner = context.run();
            if (resumed != context.data().getBoolean("opened"))
                throw new IllegalStateException("Lost action state");
            context.data().putBoolean("opened", true);
            bar.setDarkenScreen(true).setCreateWorldFog(true);
            SKY.put(owner, bar);
        }

        @Override
        public void view(ServerPlayer player, boolean present) {
            if (present) bar.addPlayer(player);
            else bar.removePlayer(player);
        }

        @Override
        public void close() {
            if (!bar.getPlayers().isEmpty()) throw new IllegalStateException("Viewers left behind");
            SKY.remove(owner);
        }
    }
}
