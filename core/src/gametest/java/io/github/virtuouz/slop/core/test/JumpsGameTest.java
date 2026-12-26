package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.combat.Jumps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** Who has a jump, if several things want it. */
public final class JumpsGameTest implements FabricGameTest {
    // What each player's jumps set off, and what is ready to take one.
    private static final Map<UUID, List<String>> READY = new HashMap<>();
    private static final Map<UUID, List<String>> ASKED = new HashMap<>();
    private static final Map<UUID, List<String>> DONE = new HashMap<>();

    static {
        // In the wrong order, as nobody knows which mod starts first.
        use("step", 100);
        use("leap", 0);
        use("a_third", 100);
        Jumps.use(
                TestGear.id("broken"),
                -1,
                player -> {
                    if (READY.getOrDefault(player.getUUID(), List.of()).contains("broken")) {
                        throw new IllegalStateException("A use with a mistake, for the test");
                    }
                    return null;
                });
    }

    private static void use(String name, int order) {
        Jumps.use(
                TestGear.id(name),
                order,
                player -> {
                    UUID id = player.getUUID();
                    ASKED.computeIfAbsent(id, key -> new ArrayList<>()).add(name);
                    return READY.getOrDefault(id, List.of()).contains(name)
                            ? () -> DONE.computeIfAbsent(id, key -> new ArrayList<>()).add(name)
                            : null;
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theFirstThatWantsAJumpHasItAlone(GameTestHelper helper) {
        ServerPlayer both = jumps(helper, "step", "leap");
        ServerPlayer one = jumps(helper, "step");
        ServerPlayer same = jumps(helper, "step", "a_third");
        ServerPlayer none = jumps(helper);
        ServerPlayer broken = jumps(helper, "broken", "step");
        ServerPlayer twice = jumps(helper, "leap");
        twice.jumpFromGround();
        ServerPlayer left = jumps(helper, "leap");
        helper.getLevel().getServer().getPlayerList().remove(left);
        left.discard();
        helper.assertTrue(
                ASKED.get(both.getUUID()).equals(List.of("leap")), "The others heard of it");
        helper.assertTrue(DONE.get(both.getUUID()) == null, "Done while the game still checks");
        helper.runAfterDelay(
                2,
                () -> {
                    did(helper, both, "leap");
                    did(helper, one, "step");
                    did(helper, same, "a_third");
                    did(helper, none);
                    did(helper, broken, "step");
                    did(helper, twice, "leap");
                    // The next jump is a new one.
                    READY.put(both.getUUID(), List.of("step"));
                    both.jumpFromGround();
                    helper.runAfterDelay(
                            2,
                            () -> {
                                did(helper, both, "leap", "step");
                                for (ServerPlayer player :
                                        List.of(both, one, same, none, broken, twice)) {
                                    helper.getLevel().getServer().getPlayerList().remove(player);
                                }
                                helper.succeed();
                            });
                });
    }

    // The mock server player is who jumps.
    @SuppressWarnings("removal")
    private static ServerPlayer jumps(GameTestHelper helper, String... ready) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        READY.put(player.getUUID(), List.of(ready));
        player.jumpFromGround();
        return player;
    }

    private static void did(GameTestHelper helper, ServerPlayer player, String... wanted) {
        List<String> done = DONE.getOrDefault(player.getUUID(), List.of());
        helper.assertTrue(done.equals(List.of(wanted)), "Did " + done);
    }
}
