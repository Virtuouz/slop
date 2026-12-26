package io.github.virtuouz.slop.bosses.bula;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class BulaWandersTest {
    @Test
    void landCanAttractHimButNeverKeepHimOut() {
        RandomSource random = RandomSource.create(388);
        BlockPos here = BlockPos.ZERO;
        BlockPos there = here.east();
        List<BlockPos> sites = List.of(here, there);
        assertEquals(here, BulaWanders.choose(sites, pos -> false, random));
        int n = 20_000;
        int preferred = 0;
        for (int i = 0; i < n; i++) {
            if (BulaWanders.choose(sites, there::equals, random).equals(there)) {
                preferred++;
            }
        }
        double p = 3.0 / 4;
        assertEquals(n * p, preferred, 5 * Math.sqrt(n * p * (1 - p)));
    }
}
