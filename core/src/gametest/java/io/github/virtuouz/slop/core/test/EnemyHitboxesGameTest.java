package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import java.util.IdentityHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

public final class EnemyHitboxesGameTest implements FabricGameTest {
    private static final Map<Entity, Entity> PARTS = new IdentityHashMap<>();

    static {
        EnemyHitboxes.registerOwner(PARTS::get);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyLiveOwnersCount(GameTestHelper test) {
        var part = test.spawn(EntityType.INTERACTION, new Vec3(1, 2, 1));
        var owner = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(2, 2, 1));
        test.assertTrue(EnemyHitboxes.owner(part) == part, "ordinary target");
        PARTS.put(part, owner);
        try {
            test.assertTrue(EnemyHitboxes.owner(part) == owner, "proxy");
            HitShare.during(
                    owner,
                    .25,
                    .75,
                    () -> {
                        HitShare.during(
                                part,
                                .5,
                                () ->
                                        test.assertTrue(
                                                HitShare.resourceOf(part) == .5,
                                                "legacy resource"));
                        test.assertTrue(
                                HitShare.resourceOf(owner) == .75 && HitShare.of(owner) == .25,
                                "nested hit");
                    });
            test.assertTrue(
                    HitShare.resourceOf(owner) == 1 && HitShare.of(owner) == 1, "after hit");
            owner.discard();
            test.assertTrue(EnemyHitboxes.owner(part) == part, "removed owner");
        } finally {
            PARTS.remove(part);
        }
        test.succeed();
    }
}
