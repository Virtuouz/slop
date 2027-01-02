package io.github.virtuouz.slop.combat.test;

import java.util.ArrayList;
import java.util.Arrays;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class KnockdownLoadGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "knockdown_load", timeoutTicks = 200)
    public void hundredZombies(GameTestHelper h) {
        var zombies = new ArrayList<Zombie>();
        for (int i = 0; i < 100; i++) {
            int x = i % 10, z = i / 10;
            h.setBlock(x, 1, z, Blocks.STONE);
            Zombie zombie = h.spawn(EntityType.ZOMBIE, new Vec3(x + .5, 2, z + .5));
            zombie.setInvulnerable(true);
            zombie.setPersistenceRequired();
            zombies.add(zombie);
        }
        h.runAfterDelay(
                150,
                () -> {
                    var server = h.getLevel().getServer();
                    long[] times = server.getTickTimesNanos().clone();
                    Arrays.sort(times);
                    System.out.println(
                            "Knockdown benchmark alive="
                                    + zombies.stream().filter(Zombie::isAlive).count()
                                    + " median_ns="
                                    + times[50]
                                    + " mean_ns="
                                    + server.getAverageTickTimeNanos()
                                    + " p95_ns="
                                    + times[94]);
                    zombies.forEach(Zombie::discard);
                    h.succeed();
                });
    }
}
