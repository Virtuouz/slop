package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.packs.client.SeenPacks;
import io.github.virtuouz.slop.packs.impl.Messages;
import io.github.virtuouz.slop.packs.impl.PackItems;
import io.github.virtuouz.slop.packs.impl.PackKind;
import io.github.virtuouz.slop.packs.impl.PackLook;
import io.github.virtuouz.slop.packs.impl.WornPacks;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * Packs for {@link BossShots}: {@code wears <me|name|others> <kind> <full|small|hidden>} puts one
 * on the player, a friend, or the players only this game knows. {@code stance <name>
 * <sneak|fly|swim|stand>} is how a friend holds themselves.
 */
final class PackSteps {
    private PackSteps() {}

    static boolean run(
            Minecraft game,
            MinecraftServer server,
            String line,
            Function<String, ServerPlayer> friends,
            List<Integer> others) {
        String[] parts = line.split(" ");
        if (parts[0].equals("stance")) {
            server.execute(() -> stand(friends.apply(parts[1]), parts[2]));
            return true;
        }
        if (!parts[0].equals("wears")) {
            return false;
        }
        PackKind kind = PackKind.valueOf(parts[2].toUpperCase(Locale.ROOT));
        PackLook look = PackLook.valueOf(parts[3].toUpperCase(Locale.ROOT));
        if (parts[1].equals("others")) {
            for (int id : others) {
                Entity other = game.level.getEntity(id);
                SeenPacks.put(new Messages.Worn(other.getUUID(), Optional.of(kind), look));
            }
            return true;
        }
        server.execute(() -> {
            ServerPlayer player =
                    parts[1].equals("me")
                            ? server.getPlayerList().getPlayers().getFirst()
                            : friends.apply(parts[1]);
            WornPacks.choose(player, look);
            WornPacks.wear(player, new ItemStack(PackItems.item(kind)));
        });
        return true;
    }

    private static void stand(ServerPlayer player, String stance) {
        player.setShiftKeyDown(stance.equals("sneak"));
        // In water these two together are swimming.
        player.setSprinting(stance.equals("swim"));
        player.setSwimming(stance.equals("swim"));
        if (stance.equals("fly")) {
            player.setOnGround(false);
            player.startFallFlying();
        } else {
            player.stopFallFlying();
        }
    }
}
