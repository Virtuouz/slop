package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import io.github.virtuouz.slop.combat.impl.weapon.spear.Spear;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class SpearGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void shieldWithTwoHandedSpear(GameTestHelper t) {
        var player = SwingEffectGameTest.player(t, ItemStack.EMPTY);
        player.setItemSlot(
                EquipmentSlot.OFFHAND, new ItemStack(net.minecraft.world.item.Items.SHIELD));
        for (String name : new String[] {"ultra_greatsword", "spear"}) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:" + name));
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
            t.assertTrue(
                    io.github.virtuouz.slop.combat.impl.dual.Dual.twoHanded(
                            player.registryAccess(), player.getMainHandItem()),
                    name + " needs both hands");
            t.assertTrue(
                    io.github.virtuouz.slop.weapons.impl.TwoHanded.blocksOffHand(player),
                    name + " cannot pair with a shield");
        }
        player.getServer().getPlayerList().remove(player);
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void distance(GameTestHelper t) {
        t.assertTrue(Spear.catches(2.2, true, 10) && Spear.catches(3.4, true, 0), "boundary");
        t.assertTrue(
                !Spear.catches(1.3, true, 0)
                        && !Spear.catches(3.41, true, 0)
                        && !Spear.catches(2.9, false, 0)
                        && !Spear.catches(2.9, true, 11),
                "outside");
        t.assertTrue(
                Spear.leverage(false, true, 1.39) == .5
                        && Spear.leverage(false, false, 2) == .5
                        && Spear.leverage(true, false, 1.2) == 1
                        && Spear.leverage(false, true, 2.9) == 1,
                "shaft and butt");
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bossKeepsMoving(GameTestHelper t) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:spear"));
        var player = SwingEffectGameTest.player(t, new ItemStack(item));
        var boss = t.spawn(EntityType.WARDEN, 2, 2, 2);
        boss.setDeltaMovement(0, 0, -.15);
        Spear.interceptMob(player, boss, boss.position(), 12);
        t.assertTrue(
                !io.github.virtuouz.slop.combat.impl.StaggerBars.interrupted(boss)
                        && boss.getDeltaMovement().z == -.15,
                "charge continues");
        player.getServer().getPlayerList().remove(player);
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void release(GameTestHelper t) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:spear"));
        var a = SwingEffectGameTest.player(t, new ItemStack(item));
        var b = SwingEffectGameTest.player(t, new ItemStack(item));
        var mob = t.spawn(EntityType.HUSK, 2, 2, 2);
        mob.setPos(a.position().add(0, 0, 2.65));
        mob.xo = mob.getX();
        mob.zo = mob.getZ();
        t.assertTrue(!Spear.approaching(a, mob), "a stationary target cannot earn a stop");
        mob.setDeltaMovement(0, 0, -.12);
        t.assertTrue(Spear.approaching(a, mob), "first approach before the first end tick");
        Spear.interceptMob(a, mob, mob.position(), 12);
        t.assertTrue(
                io.github.virtuouz.slop.combat.impl.StaggerBars.interrupted(mob),
                "attack interrupted");
        t.assertTrue(mob.getDeltaMovement().lengthSqr() == 0, "stopped");
        var x = WeaponSession.of(a);
        var y = WeaponSession.of(b);
        t.assertTrue(x.hold(mob, 4, 0) && !y.hold(mob, 4, 0), "single owner");
        x.release(mob);
        t.assertTrue(y.hold(mob, 4, 0), "interrupted");
        b.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        t.runAfterDelay(
                2,
                () -> {
                    t.assertTrue(!y.active() && x.hold(mob, 4, 0), "stowed");
                    mob.kill();
                    t.assertTrue(!x.hold(mob, 4, 0), "dead");
                    a.getServer().getPlayerList().remove(a);
                    b.getServer().getPlayerList().remove(b);
                    t.succeed();
                });
    }
}
