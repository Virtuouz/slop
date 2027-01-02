package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.weapon.*;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class SwingLoadGameTest implements FabricGameTest {
    private static ServerPlayer equip(GameTestHelper h) {
        return SwingEffectGameTest.player(
                h,
                new ItemStack(
                        BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:sword"))));
    }

    private static void leave(ServerPlayer p) {
        p.getServer().getPlayerList().remove(p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void row(GameTestHelper h) {
        var p = equip(h);
        var m = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(2, 2, 2));
        var first = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3, 2, 2));
        var second = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4, 2, 2));
        var session = WeaponSession.of(p);
        h.assertTrue(session.hold(m, 20, 0), "initial catch");
        var hits = new java.util.LinkedHashSet<net.minecraft.world.entity.LivingEntity>();
        session.drive(m, m.position().add(3, 0, 0), 3, 0, 0, hits);
        h.assertTrue(hits.contains(first) && hits.contains(second), "stopped in row");
        h.assertTrue(
                session.drive(m, m.position().add(.1, 0, 0), .1, 0, 0, hits).travel().x > .05,
                "lost hold");
        session.release(m);
        leave(p);
        h.succeed();
    }
}
