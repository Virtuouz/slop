package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** {@code /slop_bosses reset} with the shipped area, in an End where little is loaded. */
public final class ResetCommandGameTest implements FabricGameTest {
    private static final Path CONFIG =
            FabricLoader.getInstance().getConfigDir().resolve("slop_bosses_reset.json");

    private static final class Operator implements CommandSource {
        private final List<String> heard = new ArrayList<>();
        private final CommandSourceStack source;

        private Operator(ServerLevel level, int permission) {
            source =
                    level.getServer()
                            .createCommandSourceStack()
                            .withSource(this)
                            .withLevel(level)
                            .withPermission(permission);
        }

        private String run(String command) {
            heard.clear();
            source.getServer()
                    .getCommands()
                    .performPrefixedCommand(source, "slop_bosses reset " + command);
            return String.join("\n", heard);
        }

        @Override
        public void sendSystemMessage(Component message) {
            heard.add(message.getString());
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_command", timeoutTicks = 6000)
    public void onlyAConfirmedPreviewStartsAReset(GameTestHelper helper) throws IOException {
        ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        Operator operator = new Operator(helper.getLevel(), 3);
        Operator visitor = new Operator(helper.getLevel(), 2);
        String usual = Files.readString(CONFIG);

        operator.run("confirm");
        helper.assertTrue(operator.heard.get(0).startsWith("Refused"), "Nothing to confirm");
        visitor.run("preview slop_bosses:end_island");
        helper.assertTrue(!String.join("", visitor.heard).contains("Counting"), "No operator");
        helper.assertTrue(!ArenaReset.isRunning(end), "Nothing runs by itself");

        Files.writeString(CONFIG, "{\"mode\": \"off\"}");
        String off = operator.run("preview slop_bosses:end_island");
        helper.assertTrue(off.contains("off"), off);
        Files.writeString(CONFIG, "{\"mdoe\": \"off\"}");
        String typo = operator.run("preview slop_bosses:end_island");
        helper.assertTrue(typo.contains("mdoe is not a setting"), typo);
        Files.writeString(CONFIG, "{\"always_stays\": [\"minecraft:dragon_eg\"]}");
        String unknown = operator.run("preview slop_bosses:end_island");
        helper.assertTrue(unknown.startsWith("Refused"), unknown);
        Files.writeString(CONFIG, "{\"mode\": \"recorded\"}");
        String more = operator.run("preview slop_bosses:end_island everything");
        helper.assertTrue(more.contains("no more than recorded"), more);
        Files.writeString(CONFIG, usual);

        operator.run("preview slop_bosses:end_island");
        String early = operator.run("confirm");
        helper.assertTrue(early.startsWith("Refused"), "Not before the count is in: " + early);
        operator.heard.clear();
        // A count gets a few milliseconds of each tick, so how many ticks it takes depends on the
        // machine. The steps wait for its answer and not for a tick.
        var server = helper.getLevel().getServer();
        int[] countedAt = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> counted(helper, operator))
                .thenExecute(() -> {
                    helper.assertTrue(!ArenaReset.isRunning(end), "A preview starts nothing");
                    countedAt[0] = server.getTickCount();
                })
                // A minute after the count it is too late.
                .thenWaitUntil(() ->
                        helper.assertTrue(
                                server.getTickCount() > countedAt[0] + 20 * 60, "Not yet"))
                .thenExecute(() -> {
                    String late = operator.run("confirm");
                    helper.assertTrue(late.startsWith("Refused"), late);
                    operator.run("preview slop_bosses:end_island");
                    operator.heard.clear();
                })
                .thenWaitUntil(() -> counted(helper, operator))
                .thenExecute(() -> {
                    String started = operator.run("confirm");
                    helper.assertTrue(started.contains("started"), started);
                    String status = operator.run("status");
                    if (ArenaReset.isRunning(end)) {
                        helper.assertTrue(status.contains("end_island"), status);
                        helper.assertTrue(operator.run("cancel").contains("stopped"), "Cancel");
                    }
                    helper.assertTrue(!ArenaReset.isRunning(end), "Stopped or done");
                })
                .thenSucceed();
    }

    private static void counted(GameTestHelper helper, Operator operator) {
        boolean answered = String.join("\n", operator.heard).contains("Nothing was removed yet");
        if (!answered) {
            // Test ticks don't wait, so they must not run out while the count goes on.
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(5));
        }
        helper.assertTrue(answered, "No count yet");
    }
}
