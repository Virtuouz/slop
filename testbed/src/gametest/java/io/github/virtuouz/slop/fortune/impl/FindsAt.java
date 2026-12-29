package io.github.virtuouz.slop.fortune.impl;

import io.github.virtuouz.slop.core.api.fortune.Fortune;
import net.minecraft.gametest.framework.GameTestHelper;

/** For the tests of other mods, which can't see how Slop Fortune makes its finds. */
public final class FindsAt {
    private FindsAt() {}

    /** The finds around players of this score, in no place in particular. */
    public static Fortune.Finds score(GameTestHelper helper, double score) {
        return new ChestFinds(score, FortuneFiles.get(), helper.getLevel().registryAccess());
    }
}
