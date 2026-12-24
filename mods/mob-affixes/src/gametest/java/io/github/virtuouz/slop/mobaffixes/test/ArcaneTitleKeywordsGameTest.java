package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRequest;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;

public final class ArcaneTitleKeywordsGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void arcaneTitlesRefuseOtherMobs(GameTestHelper helper) {
        refused(helper, EntityType.ENDERMITE, Keywords.VOID_HERALD);
        refused(helper, EntityType.EVOKER, Keywords.HEXMOTHER);
        refused(helper, EntityType.WITCH, Keywords.ARCHSUMMONER);
        helper.succeed();
    }

    private static void refused(GameTestHelper helper, EntityType<?> type, Keyword keyword) {
        try {
            AffixRequest.parse(EntityType.getKey(type), keyword.id());
            helper.fail(keyword.id() + " should be refused on " + type.toShortString());
        } catch (AffixRequest.InvalidRequestException expected) {
            // Refused.
        }
    }
}
