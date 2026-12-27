package io.github.virtuouz.slop.biomes.growth.shape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CellsTest {
    private static final Land FLAT =
            new Land() {
                @Override
                public int at(int x, int z) {
                    return -1;
                }

                @Override
                public int above() {
                    return 20;
                }
            };

    @Test
    void aBushCanStandAloneButACrownCannotLoseAllItsWood() {
        Cells bush = new Cells(8, 20);
        bush.put(0, 0, 0, Role.LEAF, 0);
        bush.settle(FLAT);
        assertEquals(Role.LEAF, bush.role(0, 0, 0));

        Cells crown = new Cells(8, 20);
        crown.put(0, 4, 0, Role.WOOD, Cells.Y);
        crown.put(1, 4, 0, Role.LEAF, 0);
        crown.settle(FLAT);
        assertEquals(0, crown.size());
    }

    @Test
    void leavesStopAtTheDecayDistance() {
        Cells tree = new Cells(8, 20);
        tree.put(0, 0, 0, Role.WOOD, Cells.Y);
        for (int x = 1; x <= 7; x++) {
            tree.put(x, 0, 0, Role.LEAF, 0);
        }
        tree.settle(FLAT);
        assertEquals(6, Cells.number(tree.get(6, 0, 0)));
        assertNull(tree.role(7, 0, 0));
    }

    @Test
    void onlyWoodRootsAndRockWithoutFeetAskForGround() {
        Cells cells = new Cells(16, 20);
        cells.put(0, 0, 0, Role.WOOD, Cells.Y);
        cells.put(1, 0, 0, Role.LEAF, 0);
        cells.put(2, 0, 0, Role.WOOD, Cells.Y);
        cells.put(4, 0, 0, Role.ROOT, Cells.Y);
        cells.put(6, 0, 0, Role.ROCK, Cells.Y);
        cells.put(8, 2, 0, Role.WOOD, Cells.Y);
        cells.foot(8, 2, 0);
        Set<Integer> asked = new HashSet<>();
        cells.settle(
                new Land() {
                    @Override
                    public int at(int x, int z) {
                        asked.add(x);
                        return x == 2 ? NONE : -1;
                    }

                    @Override
                    public int above() {
                        return 20;
                    }
                });
        assertEquals(Set.of(0, 2, 4, 6), asked);
        assertEquals(Role.WOOD, cells.role(0, 0, 0));
        assertEquals(1, Cells.number(cells.get(1, 0, 0)));
        assertNull(cells.role(2, 0, 0), "A leaf cannot hold up wood");
        assertEquals(Role.ROOT, cells.role(4, 0, 0));
        assertEquals(Role.ROCK, cells.role(6, 0, 0));
        assertEquals(Role.WOOD, cells.role(8, 2, 0));
    }
}
