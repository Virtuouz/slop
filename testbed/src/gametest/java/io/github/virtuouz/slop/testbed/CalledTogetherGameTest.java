package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.bosses.called.CalledCreature;
import io.github.virtuouz.slop.bosses.called.CalledMobs;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.follower.FollowerKind;
import io.github.virtuouz.slop.bosses.follower.FollowerKinds;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** What bosses call, next to the mods that only know it through the core. */
public final class CalledTogetherGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void whatBelongsToAFightIsNeitherEliteNorStrong(GameTestHelper helper) {
        List<EntityType<?>> types = new ArrayList<>();
        types.add(CalledMobs.creature());
        types.add(CalledMobs.portal());
        for (FollowerKind kind : FollowerKinds.kinds()) {
            types.add(FollowerKinds.type(kind.name()));
        }
        // Even where a mod takes it for one.
        String mark = "called_together_strong";
        GearSource.strongMobs(mob -> mob.getTags().contains(mark));
        for (EntityType<?> type : types) {
            Mob mob = (Mob) type.create(helper.getLevel());
            helper.assertFalse(AffixedMobs.isEligible(mob), type + " may become an elite");
            helper.assertTrue(Immovable.is(mob), type + " can be thrown and held");
            mob.addTag(mark);
            helper.assertTrue(GearSource.of(mob) == GearSource.MOB, type + " is a strong mob");
        }
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(AffixedMobs.isEligible(zombie), "No zombie");
        helper.assertFalse(Immovable.is(zombie), "A zombie can't be thrown");
        zombie.addTag(mark);
        helper.assertTrue(GearSource.of(zombie) == GearSource.STRONG_MOB, "No strong zombie");
        helper.succeed();
    }

    // Alone, as the boss would look for the players of other tests.
    @GameTest(template = EMPTY_STRUCTURE, batch = "called_downed", timeoutTicks = 1200)
    public void theyTurnFromWhoeverIsDown(GameTestHelper helper) {
        // The boss calls them out of the ground around it, also beyond the test's own chunk.
        ChunkPos.rangeClosed(new ChunkPos(helper.absolutePos(BlockPos.ZERO)), 1)
                .forEach(chunk -> helper.getLevel().setChunkForced(chunk.x, chunk.z, true));
        ServerPlayer first = join(helper, 2);
        ServerPlayer second = join(helper, 6);
        Boss boss = Bosses.type("placeholder").create(helper.getLevel());
        boss.moveTo(helper.absoluteVec(new Vec3(4, 2, 1)));
        boss.setNoAi(true);
        helper.getLevel().addFreshEntity(boss);
        long[] downAt = {0};
        boolean[] called = {false};
        helper.onEachTick(() -> {
            try {
                if (!called[0]) {
                    // It has arrived, however long the chunks took.
                    called[0] = boss.tickCount > 60;
                    helper.assertTrue(
                            !called[0] || boss.attacks().cast("rising") == null, "Calls nobody");
                } else if (downAt[0] == 0) {
                    helper.assertTrue(helper.getTick() < 1000, "They don't spread");
                    if (after(boss, first) > 0 && after(boss, second) > 0) {
                        first.invulnerableTime = 0;
                        first.hurt(first.damageSources().cactus(), 1000);
                        helper.assertTrue(Downed.is(first), "Not down");
                        downAt[0] = helper.getTick();
                    }
                } else if (helper.getTick() == downAt[0] + 15) {
                    helper.assertTrue(after(boss, first) == 0, "After who is down");
                    helper.assertTrue(after(boss, second) > 0, "After nobody");
                    leave(helper, boss, first, second);
                    helper.succeed();
                }
            } catch (GameTestAssertException e) {
                leave(helper, boss, first, second);
                throw e;
            }
        });
    }

    /** Also after a failure: players who stay would be company in other tests. */
    private static void leave(
            GameTestHelper helper, Boss boss, ServerPlayer first, ServerPlayer second) {
        boss.discard();
        first.server.getPlayerList().remove(first);
        first.server.getPlayerList().remove(second);
        ChunkPos.rangeClosed(new ChunkPos(helper.absolutePos(BlockPos.ZERO)), 1)
                .forEach(chunk -> helper.getLevel().setChunkForced(chunk.x, chunk.z, false));
    }

    private static long after(Boss boss, ServerPlayer player) {
        return boss.followers().called().creatures().stream()
                .map(CalledCreature::prey)
                .filter(player::equals)
                .count();
    }

    private static ServerPlayer join(GameTestHelper helper, double x) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "stands"), false);
        ServerPlayer player =
                new ServerPlayer(
                        server,
                        helper.getLevel(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(x, 2, 4)));
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        player.setHealth(500);
        return player;
    }
}
