package io.github.virtuouz.slop.vigils.fire;

import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.journey.Trip;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Sitting down at a fire until it knows the player. Leads nowhere. */
final class RestTrip implements Trip {
    private static final ResourceLocation PICTURE = SlopVigils.id("rest");

    private final MinecraftServer server;
    private final UUID id;
    private final Vec3 focus;

    RestTrip(MinecraftServer server, Fire fire) {
        this.server = server;
        id = fire.id();
        focus = Vec3.atBottomCenterOf(fire.at().pos());
    }

    @Override
    public ResourceLocation picture() {
        return PICTURE;
    }

    @Override
    public double seconds(boolean fighting) {
        return SlopVigils.CONFIG.get().restingSeconds();
    }

    @Override
    public Vec3 focus() {
        return focus;
    }

    @Override
    public Optional<Component> hindrance(ServerPlayer player) {
        return FireTrip.hindranceHere(player, Fires.of(server).get(id));
    }

    @Override
    public Optional<Component> end(ServerPlayer player) {
        Fire fire = Fires.of(server).get(id);
        if (fire == null) {
            return Optional.of(Component.translatable("slop_vigils.why.gone_here"));
        }
        Known.teach(player, fire);
        Visits.show(player, fire);
        Visits.tell(
                player,
                Component.translatable("slop_vigils.known", fire.title())
                        .withStyle(ChatFormatting.GOLD));
        return Optional.empty();
    }

    @Override
    public boolean leads() {
        return false;
    }
}
