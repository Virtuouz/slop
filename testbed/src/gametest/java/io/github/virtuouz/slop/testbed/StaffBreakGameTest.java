package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.cast.Cooldowns;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class StaffBreakGameTest implements FabricGameTest {
    static ItemStack weapon() {
        return new ItemStack(MagicItems.FORCE_STAFF);
    }

    private static void hits(GameTestHelper h, ServerPlayer p, Mob mob, int n) {
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        var damage = ServerLivingEntityEvents.ALLOW_DAMAGE.invoker();
        for (int i = 0; i < n; i++) {
            h.assertTrue(
                    !damage.allowDamage(p, p.damageSources().mobAttack(mob), 5), "hit leaked " + i);
            if (i < 2) h.assertTrue(!Knockdown.active(p), "early fall");
        }
    }

    private static void finish(GameTestHelper h, ServerPlayer p) {
        p.server.getPlayerList().remove(p);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void burstAndRoll(GameTestHelper h) {
        var p = SwingEffectGameTest.player(h, weapon(), new Vec3(3.5, 2, 3.5));
        var zombie = EntityType.ZOMBIE.create(h.getLevel());
        zombie.moveTo(h.absoluteVec(new Vec3(3.5, 2, 5)));
        io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs.assign(
                zombie,
                io.github.virtuouz.slop.mobaffixes.mob.Tier.NONE,
                java.util.List.of(),
                false);
        h.getLevel().addFreshEntity(zombie);
        // NoAI also disables travel. Keep normal physics for the return blast.
        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                .setBaseValue(0);
        zombie.getAttribute(
                        net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)
                .setBaseValue(0);
        zombie.setOnGround(true);
        var at = zombie.position();
        Stagger.add(p, p.damageSources().mobAttack(zombie), 17);
        hits(h, p, zombie, 3);
        h.assertTrue(
                Knockdown.active(p) && Knockdown.motion(p).strength() == 2.75f,
                "wrong excess " + Knockdown.motion(p) + " width " + zombie.getBbWidth());
        h.assertTrue(!Casting.attack(p) && !Rolling.replaced(p), "fall controls");
        h.runAfterDelay(
                14,
                () -> {
                    try {
                        h.assertTrue(
                                zombie.getZ() > at.z + .5,
                                "burst lost " + zombie.position().subtract(at));
                        h.assertTrue(
                                Rolls.roll(p, 1, 0, -1) && !Knockdown.active(p),
                                "no recovery roll");
                    } finally {
                        p.server.getPlayerList().remove(p);
                    }
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lowerBeforeThird(GameTestHelper h) {
        var p = SwingEffectGameTest.player(h, weapon());
        var mob = h.spawn(EntityType.ZOMBIE, 3, 2, 4);
        hits(h, p, mob, 2);
        p.releaseUsingItem();
        h.assertTrue(
                ServerLivingEntityEvents.ALLOW_DAMAGE
                                .invoker()
                                .allowDamage(p, p.damageSources().mobAttack(mob), 5)
                        && !Knockdown.active(p),
                "lowered shell broke");
        finish(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void quickBossAndProtectedReel(GameTestHelper h) {
        var p = SwingEffectGameTest.player(h, weapon(), new Vec3(3.5, 2, 3.5));
        var boss = h.spawn(EntityType.WARDEN, 3, 2, 5);
        boss.setNoAi(true);
        hits(h, p, boss, 3);
        h.assertTrue(
                Knockdown.active(p) && Math.abs(Knockdown.motion(p).strength() - 1.7) < .001,
                "boss quick hit " + Knockdown.motion(p));
        h.runAfterDelay(
                45,
                () -> {
                    h.assertTrue(Stagger.protectedBar(p), "protection lost");
                    Cooldowns.end(p);
                    hits(h, p, boss, 3);
                    h.assertTrue(!Knockdown.active(p) && !Casting.attack(p), "protected break");
                });
        h.runAfterDelay(
                56,
                () -> {
                    h.assertTrue(Casting.attack(p), "reel stuck");
                    finish(h, p);
                });
    }
}
