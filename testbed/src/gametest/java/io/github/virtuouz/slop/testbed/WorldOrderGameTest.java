package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.CoreConfig;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.gate.Gates;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import io.github.virtuouz.slop.core.impl.GateRules;
import io.github.virtuouz.slop.core.impl.GateStore;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/**
 * The order of our world with all mods, played through by the signals the mods send. Each test is
 * over within its tick and alone in its batch, as facts and configs are the server's.
 */
public final class WorldOrderGameTest implements FabricGameTest {
    private static final List<String> TITLES =
            List.of(
                    "gravelord",
                    "bone_sovereign",
                    "walking_cataclysm",
                    "silk_tyrant",
                    "void_herald",
                    "hexmother",
                    "archsummoner");

    @GameTest(template = EMPTY_STRUCTURE, batch = "world_order")
    public void theOrderPlayedThrough(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        forget(server);
        closed(helper, "aveline", "ondine", "morwenna", "celophane");

        // One family, however often and at either rank, is one.
        miniboss(server, "minecraft:zombie", "netherite", "gravelord");
        miniboss(server, "minecraft:husk", "nether_star", "gravelord");
        miniboss(server, "minecraft:spider", "netherite", "silk_tyrant");
        closed(helper, "aveline", "ondine");
        miniboss(server, "minecraft:witch", "nether_star", "hexmother");
        open(helper, "aveline", "ondine");
        closed(helper, "morwenna", "celophane");

        boss(server, "slop_bosses", "slop_bosses:aveline");
        closed(helper, "morwenna");
        boss(server, "slop_bosses", "slop_bosses:ondine");
        open(helper, "morwenna");
        closed(helper, "celophane");

        boss(server, "minecraft", "minecraft:ender_dragon");
        open(helper, "celophane");

        forget(server);
        boss(server, "minecraft", "minecraft:ender_dragon");
        open(helper, "celophane");
        forget(server);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "world_order_switch")
    public void theSwitchOpensEveryGate(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        forget(server);
        CoreConfig before = SlopCore.CONFIG.get();
        GateStore.of(server).set(gate("morwenna"), false);
        SlopCore.CONFIG.save(new CoreConfig(before.debugLogging(), false, before.armorGems()));
        for (String boss : List.of("aveline", "ondine", "morwenna", "celophane")) {
            helper.assertTrue(
                    Gates.check(server, gate(boss)).equals(Gates.Answer.OPEN),
                    boss + " open, with no hint");
        }
        SlopCore.CONFIG.save(before);
        GateStore.of(server).set(gate("morwenna"), null);
        closed(helper, "aveline", "ondine", "morwenna", "celophane");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "world_order_titles")
    public void tooFewTitlesAreNoticed(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        forget(server);
        var before = SlopMobAffixes.CONFIG.get();
        try {
            helper.assertTrue(GateRules.unreachable(server).isEmpty(), "all titles");
            // Three are still enough.
            switchOff(TITLES.subList(0, 4));
            helper.assertTrue(GateRules.unreachable(server).isEmpty(), "three titles");
            switchOff(TITLES.subList(0, 5));
            Map<ResourceLocation, Set<ResourceLocation>> stuck = GateRules.unreachable(server);
            helper.assertTrue(
                    stuck.keySet().equals(Set.of(gate("aveline"), gate("ondine"))),
                    "two titles: " + stuck);
            helper.assertTrue(stuck.get(gate("aveline")).size() == 5, "what is off: " + stuck);
            // Opened by an operator, or earned before, it is no dead end.
            GateStore.of(server).set(gate("aveline"), true);
            TITLES.subList(0, 3).forEach(title -> miniboss(server, "a:b", "netherite", title));
            helper.assertTrue(GateRules.unreachable(server).isEmpty(), "earned before");
        } finally {
            SlopMobAffixes.CONFIG.save(before);
            GateStore.of(server).set(gate("aveline"), null);
            forget(server);
        }
        helper.succeed();
    }

    /** As a config file in which these titles are switched off. */
    private static void switchOff(List<String> titles) {
        var codec = io.github.virtuouz.slop.mobaffixes.config.AffixConfig.CODEC;
        var json =
                codec.encodeStart(
                                com.mojang.serialization.JsonOps.INSTANCE,
                                SlopMobAffixes.CONFIG.get())
                        .getOrThrow()
                        .getAsJsonObject();
        TITLES.forEach(title ->
                json.getAsJsonObject("keywords")
                        .getAsJsonObject(title)
                        .addProperty("enabled", !titles.contains(title)));
        SlopMobAffixes.CONFIG.save(
                codec.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow());
    }

    private static ResourceLocation gate(String boss) {
        return ResourceLocation.fromNamespaceAndPath("slop_bosses", "spawn/" + boss);
    }

    private static void open(GameTestHelper helper, String... bosses) {
        for (String boss : bosses) {
            helper.assertTrue(
                    Gates.check(helper.getLevel().getServer(), gate(boss)).open(), boss + " open");
        }
    }

    private static void closed(GameTestHelper helper, String... bosses) {
        for (String boss : bosses) {
            Gates.Answer answer = Gates.check(helper.getLevel().getServer(), gate(boss));
            helper.assertTrue(!answer.open(), boss + " closed");
            helper.assertTrue(
                    !answer.hint().orElseThrow().getString().isEmpty(), boss + " has a hint");
        }
    }

    private static void forget(MinecraftServer server) {
        Facts world = Facts.world(server);
        TITLES.forEach(title ->
                world.clear(
                        ResourceLocation.fromNamespaceAndPath(
                                "slop_mob_affixes", "slain_title/" + title)));
        world.clear(ResourceLocation.parse("slop_bosses:slain/aveline"));
        world.clear(ResourceLocation.parse("slop_bosses:slain/ondine"));
        world.clear(ResourceLocation.parse("minecraft:slain/ender_dragon"));
    }

    private static void miniboss(MinecraftServer server, String mob, String rank, String title) {
        Map<String, String> values = new HashMap<>();
        values.put("source", "slop_mob_affixes");
        values.put("boss", mob);
        values.put("rank", rank);
        values.put("titled", "true");
        values.put("title", title);
        Signals.send(server, new Signal(Signals.BOSS_DIED, values, Set.of()));
    }

    private static void boss(MinecraftServer server, String source, String boss) {
        Signals.send(
                server,
                new Signal(Signals.BOSS_DIED, Map.of("source", source, "boss", boss), Set.of()));
    }
}
