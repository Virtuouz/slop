package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.Party.at;

import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/** What the world remembers of a miniboss. */
public final class BossMemoryGameTest implements FabricGameTest {
    // New players can't be hurt before this.
    private static final int HURTABLE = 65;

    @GameTest(template = EMPTY_STRUCTURE, batch = "boss_memory", timeoutTicks = 200)
    public void everyoneInTheFightHasItInTheirRecord(GameTestHelper helper) {
        Party party = new Party(helper, 73, at(-4, 6), at(4, 6), at(0, 8));
        Mob boss = party.boss(Keywords.GRAVELORD, EntityType.ZOMBIE, 0, 0);
        ResourceLocation family = id("slain/minecraft/zombie");
        ResourceLocation rank = id("slain/minecraft/zombie/netherite");
        ResourceLocation title = id("slain_title/gravelord");
        helper.runAtTickTime(
                HURTABLE,
                () -> {
                    MinecraftServer server = party.level().getServer();
                    party.engage(boss);
                    List<ServerPlayer> all = List.copyOf(party.players);
                    party.remove(all.get(1), Party.Gone.DIES);
                    party.remove(all.get(2), Party.Gone.LEAVES);
                    long before = Facts.world(server).get(family).count();
                    long ranked = Facts.world(server).get(rank).count();
                    long titled = Facts.world(server).get(title).count();
                    boss.kill();
                    helper.assertTrue(boss.isDeadOrDying(), "dead");
                    helper.assertTrue(
                            Facts.world(server).get(family).count() == before + 1
                                    && Facts.world(server).get(rank).count() == ranked + 1
                                    && Facts.world(server).get(title).count() == titled + 1,
                            "the world has it once");
                    for (ServerPlayer player : all) {
                        Facts record = Facts.player(server, player.getUUID());
                        helper.assertTrue(
                                record.get(family).count() == 1 && record.get(rank).count() == 1,
                                "in the record of each who was in it");
                    }
                    party.end();
                });
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_mob_affixes", path);
    }
}
