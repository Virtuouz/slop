package io.github.virtuouz.slop.magic.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Players and enemies for the tests. */
final class Casters {
    static final double BLOW = 6;

    private Casters() {}

    /** Looks along the test's z. */
    static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "magic-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(at);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setNoGravity(true);
        arm(player);
        return player;
    }

    static void arm(ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagicItems.WAND));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(MagicItems.SPELL_BOOK));
    }

    static void remove(ServerPlayer player) {
        player.server.getPlayerList().remove(player);
    }

    static void end(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            remove(player);
        }
        helper.succeed();
    }

    static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    /**
     * One that stands still, but can be thrown.
     *
     * <p>"No free will" takes a mob's goals, but leaves those that choose its target. A husk beside
     * a player then turns to them at a moment its own dice choose, in the middle of a test. These
     * are after nobody but whom a test gives them.
     */
    static Mob enemy(GameTestHelper helper, EntityType<? extends Mob> type, Vec3 at) {
        Mob mob = helper.spawnWithNoFreeWill(type, at);
        try {
            var field = Mob.class.getDeclaredField("targetSelector");
            field.setAccessible(true);
            ((GoalSelector) field.get(mob)).removeAllGoals(goal -> true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return mob;
    }

    static ResourceLocation spell(String name) {
        return SlopMagic.id(name);
    }

    /** As the command does it: without a rest. */
    static boolean cast(ServerPlayer player, String spell, double strength) {
        return Spells.cast(player, spell(spell), new Source(Source.COMMAND, strength, BLOW, false));
    }
}
