package io.github.virtuouz.slop.core.test;

import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.condition.Condition;
import io.github.virtuouz.slop.core.api.condition.Condition.Outcome;
import io.github.virtuouz.slop.core.api.gate.Gates;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.impl.GateRules;
import io.github.virtuouz.slop.core.impl.GateStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.DimensionDataStorage;

public final class GateGameTest implements FabricGameTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_core_test", path);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aGateOpensOnceItsFactHolds(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Facts.world(server).clear(id("door_key"));
        Gates.Answer closed = Gates.check(server, id("door"));
        helper.assertTrue(!closed.open(), "closed");
        helper.assertTrue(
                closed.hint().orElseThrow().getString().equals("The door waits for its key"),
                "with its hint");
        helper.assertTrue(Gates.check(server, id("door")).equals(closed), "the same again");
        Facts.world(server).record(id("door_key"));
        helper.assertTrue(Gates.check(server, id("door")).equals(Gates.Answer.OPEN), "open");
        helper.assertTrue(Gates.check(server, id("nobody_defined_it")).open(), "undefined");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aGateCanAskTheOneWhoTries(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        UUID was = UUID.randomUUID();
        Facts.player(server, was).record(id("own_deed"));
        helper.assertTrue(Gates.check(server, id("own"), was).open(), "who did it");
        helper.assertTrue(!Gates.check(server, id("own"), UUID.randomUUID()).open(), "another");
        helper.assertTrue(!Gates.check(server, id("own")).open(), "nobody");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void brokenAndMissingLeaveNothingClosed(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        for (String broken : new String[] {"broken_json", "misspelt"}) {
            helper.assertTrue(GateRules.broken().contains(id(broken)), "listed: " + broken);
            helper.assertTrue(Gates.check(server, id(broken)).open(), "open: " + broken);
        }
        helper.assertTrue(GateRules.loaded().contains(id("missing_mod")), "read");
        helper.assertTrue(Gates.check(server, id("missing_mod")).open(), "nothing to wait for");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void conditions(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        String prefix = "slop_core_test:c" + UUID.randomUUID() + "/";
        Facts.world(server).set(ResourceLocation.parse(prefix + "a"), 1);
        Facts.world(server).set(ResourceLocation.parse(prefix + "b"), 3);
        String yes = "{'fact':'%sa'}".formatted(prefix);
        String three = "{'fact':'%sb','at_least':3}".formatted(prefix);
        String four = "{'fact':'%sb','at_least':4}".formatted(prefix);
        String no = "{'fact':'%sc'}".formatted(prefix);
        // A mod of ours that isn't there, and another one that a file names.
        String gone = "{'fact':'slop_gone:x'}";
        String needy = "{'fact':'mypack:x','needs':'not_installed'}";
        String own = "{'fact':'mypack:x'}";

        expect(helper, Outcome.MET, three);
        expect(helper, Outcome.UNMET, four);
        expect(helper, Outcome.UNMET, no);
        expect(helper, Outcome.MET, "{'all':[" + yes + "," + three + "]}");
        expect(helper, Outcome.UNMET, "{'all':[" + yes + "," + no + "]}");
        expect(helper, Outcome.MET, "{'any':[" + no + "," + yes + "]}");
        expect(helper, Outcome.UNMET, "{'any':[" + no + "," + four + "]}");
        expect(helper, Outcome.MET, "{'not':" + no + "}");
        expect(helper, Outcome.UNMET, "{'not':" + yes + "}");
        String two = "{'at_least':2,'of':[" + yes + "," + no + "," + three + "]}";
        expect(helper, Outcome.MET, two);
        expect(helper, Outcome.UNMET, "{'at_least':2,'of':[" + yes + "," + no + "," + four + "]}");

        expect(helper, Outcome.LEFT_OUT, gone);
        expect(helper, Outcome.LEFT_OUT, needy);
        // A pack's own facts have no mod behind them.
        expect(helper, Outcome.UNMET, own);
        expect(helper, Outcome.LEFT_OUT, "{'not':" + gone + "}");
        expect(helper, Outcome.MET, "{'all':[" + yes + "," + gone + "]}");
        expect(helper, Outcome.UNMET, "{'any':[" + no + "," + gone + "]}");
        expect(helper, Outcome.LEFT_OUT, "{'any':[" + needy + "," + gone + "]}");
        // Two of three, with only one left: that one is enough.
        expect(helper, Outcome.MET, "{'at_least':2,'of':[" + yes + "," + gone + "," + gone + "]}");
        expect(helper, Outcome.UNMET, "{'at_least':2,'of':[" + no + "," + gone + "," + gone + "]}");

        for (String wrong :
                new String[] {
                    "{}",
                    "{'all':[]}",
                    "{'fact':'Not An ID'}",
                    "{'fact':'a:b','at_least':0}",
                    "{'fact':'a:b','whose':'everyone'}",
                    "{'at_least':2,'of':[" + yes + "]}",
                    "{'of':[" + yes + "]}",
                    "{'any':[" + yes + "],'all':[" + yes + "]}"
                }) {
            helper.assertTrue(parse(wrong).isError(), "refused: " + wrong);
        }
        // Written out again, it means the same.
        Condition read = parse("{'not':" + two + "}").getOrThrow();
        var written = Condition.CODEC.encodeStart(JsonOps.INSTANCE, read).getOrThrow();
        helper.assertTrue(
                Condition.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow().test(server, null)
                        == Outcome.UNMET,
                "written: " + written);
        helper.succeed();
    }

    private static com.mojang.serialization.DataResult<Condition> parse(String json) {
        return Condition.CODEC.parse(
                JsonOps.INSTANCE, JsonParser.parseString(json.replace('\'', '"')));
    }

    private static void expect(GameTestHelper helper, Outcome outcome, String json) {
        Outcome answer = parse(json).getOrThrow().test(helper.getLevel().getServer(), null);
        helper.assertTrue(answer == outcome, json + " is " + answer);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void operatorsHoldGatesOpenOrClosed(GameTestHelper helper)
            throws CommandSyntaxException, IOException {
        MinecraftServer server = helper.getLevel().getServer();
        CommandSourceStack nether =
                server.createCommandSourceStack().withLevel(server.getLevel(Level.NETHER));
        run(nether, "slop gates open slop_core_test:held");
        helper.assertTrue(Gates.check(server, id("held")).open(), "held open");

        Path folder = Files.createTempDirectory("slop-gates");
        DimensionDataStorage out = storage(helper, folder);
        GateStore store = GateStore.of(server);
        store.setDirty();
        out.set(GateStore.NAME, store);
        out.save();
        store.setDirty();
        GateStore read = storage(helper, folder).computeIfAbsent(GateStore.FACTORY, GateStore.NAME);
        helper.assertTrue(
                read != store && Boolean.TRUE.equals(read.get(id("held"))), "read from disk");
        try (var files = Files.list(folder)) {
            files.forEach(file -> file.toFile().delete());
        }
        Files.delete(folder);

        run(nether, "slop gates reset slop_core_test:held");
        helper.assertTrue(!Gates.check(server, id("held")).open(), "its data decides again");
        run(nether, "slop gates close slop_core_test:undefined_one");
        helper.assertTrue(
                Gates.check(server, id("undefined_one")).hint().isPresent(), "closed, with a hint");
        helper.assertTrue(run(nether, "slop gates list") >= 1, "listed");
        run(nether, "slop gates reset slop_core_test:undefined_one");
        helper.succeed();
    }

    private static int run(CommandSourceStack source, String command)
            throws CommandSyntaxException {
        return source.getServer().getCommands().getDispatcher().execute(command, source);
    }

    private static DimensionDataStorage storage(GameTestHelper helper, Path folder) {
        return new DimensionDataStorage(
                folder.toFile(),
                helper.getLevel().getServer().getFixerUpper(),
                helper.getLevel().registryAccess());
    }
}
