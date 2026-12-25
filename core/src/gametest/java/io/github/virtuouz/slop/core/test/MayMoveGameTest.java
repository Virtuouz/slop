package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Who may be thrown or taken through walls. */
public final class MayMoveGameTest implements FabricGameTest {
    private static final ResourceLocation LEAP = TestGear.id("leap");
    private static final Set<UUID> BOUND = Collections.synchronizedSet(new HashSet<>());
    private static final Set<UUID> BROKEN = Collections.synchronizedSet(new HashSet<>());
    private static final Set<UUID> HELD = Collections.synchronizedSet(new HashSet<>());

    static {
        MayMove.rule(
                TestGear.id("bound"),
                request ->
                        BOUND.contains(request.player().getUUID())
                                        && request.by().equals(LEAP)
                                        && request.to().map(to -> to.y > 100).orElse(true)
                                ? Optional.of(Component.literal("bound"))
                                : Optional.empty());
        MayMove.rule(
                TestGear.id("broken"),
                request -> {
                    if (BROKEN.contains(request.player().getUUID())) {
                        throw new IllegalStateException("A rule with a mistake, for the test");
                    }
                    return Optional.empty();
                });
        Held.when(player -> HELD.contains(player.getUUID()));
    }

    // The mock server player is who is asked about.
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void rulesRefuseByPlayerByWhatAndWhere(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerPlayer other = helper.makeMockServerPlayerInLevel();
        UUID id = player.getUUID();
        helper.assertTrue(MayMove.ask(request(player, LEAP, null)), "Nobody objects");
        BOUND.add(id);
        helper.assertTrue(
                MayMove.refusal(request(player, LEAP, null))
                        .map(Component::getString)
                        .equals(Optional.of("bound")),
                "Without a reason");
        helper.assertFalse(MayMove.ask(request(player, LEAP, null)), "A leap");
        helper.assertFalse(MayMove.ask(request(player, LEAP, new Vec3(0, 200, 0))), "Far up");
        helper.assertTrue(MayMove.ask(request(player, LEAP, new Vec3(0, 50, 0))), "Not far up");
        helper.assertTrue(MayMove.ask(request(player, TestGear.id("step"), null)), "A step");
        helper.assertTrue(MayMove.ask(request(other, LEAP, null)), "Somebody else");
        BOUND.remove(id);
        BROKEN.add(id);
        helper.assertFalse(MayMove.ask(request(player, LEAP, null)), "A broken rule allows it");
        helper.assertTrue(MayMove.ask(request(other, LEAP, null)), "Broken for one only");
        BROKEN.remove(id);
        HELD.add(id);
        helper.assertFalse(MayMove.ask(request(player, LEAP, null)), "Held by something else");
        HELD.remove(id);
        helper.assertTrue(MayMove.ask(request(player, LEAP, null)), "Free again");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.getLevel().getServer().getPlayerList().remove(other);
        helper.succeed();
    }

    private static MayMove.Request request(ServerPlayer player, ResourceLocation by, Vec3 to) {
        return new MayMove.Request(player, by, Optional.ofNullable(to));
    }
}
