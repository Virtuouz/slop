package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.hole.BlackHole;
import io.github.virtuouz.slop.bosses.hole.BlackHoles;
import io.github.virtuouz.slop.bosses.hole.HoleLook;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Opening, closing and the command of the black hole. What it looks like is for eyes. */
public final class HoleGameTest implements FabricGameTest {
    private static List<BlackHole> holes(Scene scene, Vec3 at) {
        return scene.level.getEntitiesOfClass(BlackHole.class, AABB.ofSize(at, 4, 4, 4));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void holeClosesByItself(GameTestHelper helper) {
        Scene scene = new Scene(helper, 180);
        Vec3 at = scene.spot(0.5, 0.5).add(0, 20, 0);
        HoleLook look = HoleLook.DOOM.aimedAt(new Vec3(5, -20, 0), 9, 12);
        BlackHole hole = BlackHoles.open(scene.level, at, look, 20);
        scene.check(hole != null && !hole.isCollapsing(), "It opens");
        scene.check(hole.look().equals(look), "Its look: " + hole.look());
        scene.after(25, () -> scene.check(hole.isCollapsing() && !hole.isRemoved(), "Collapses"));
        int gone = 20 + look.closeTicks() + HoleLook.GLOW_TICKS;
        scene.after(gone - 5, () -> scene.check(!hole.isRemoved(), "Gone before its glow"));
        scene.after(
                gone + 5,
                () -> {
                    scene.check(hole.isRemoved(), "Still there");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses_hole_command", timeoutTicks = 200)
    public void operatorsCanOpenAndCloseOne(GameTestHelper helper) {
        Scene scene = new Scene(helper, 181);
        var server = scene.level.getServer();
        Vec3 at = scene.spot(0.5, 0.5).add(0, 10, 0);
        var source =
                server.createCommandSourceStack()
                        .withLevel(scene.level)
                        .withPosition(scene.spot(8.5, 0.5))
                        .withSuppressedOutput();
        String open = "slop_bosses hole open " + at.x + " " + at.y + " " + at.z;
        server.getCommands().performPrefixedCommand(source, open + " {radius:999.0f}");
        scene.check(holes(scene, at).isEmpty(), "A radius out of range is refused");
        server.getCommands()
                .performPrefixedCommand(source, open + " {radius:2.5f,speed:2.0f,hot:255}");
        List<BlackHole> found = holes(scene, at);
        scene.check(found.size() == 1, "Opened: " + found);
        BlackHole hole = found.getFirst();
        scene.check(hole.look().radius() == 2.5F && hole.look().colors().hot() == 255, "Settings");
        scene.check(hole.look().tilt() != HoleLook.DOOM.tilt(), "Turned to who opened it");
        scene.check(hole.look().reach() == HoleLook.DOOM.reach(), "The rest is Doom's");
        scene.check(hole.look().colors().accentAmount() == 1, "With Doom's gold");
        hole.discard();
        server.getCommands()
                .performPrefixedCommand(source, open + " {preset:\"orange\",radius:3.0f}");
        BlackHole orange =
                holes(scene, at).stream().filter(one -> !one.isRemoved()).findFirst().orElseThrow();
        scene.check(orange.look().colors().equals(HoleLook.ORANGE.colors()), "The preset");
        scene.check(orange.look().radius() == 3, "Settings over the preset");
        hole = orange;
        server.getCommands().performPrefixedCommand(source, "slop_bosses hole close");
        scene.check(hole.isCollapsing(), "Collapses");
        hole.discard();
        scene.end();
    }
}
