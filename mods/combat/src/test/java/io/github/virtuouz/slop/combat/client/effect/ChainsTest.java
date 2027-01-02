package io.github.virtuouz.slop.combat.client.effect;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ChainsTest {
    @Test
    void onlyRegisteredItemsReplaceWorldLinks() {
        var item = ResourceLocation.parse("test:articulated");
        Chains.heldLinks(item);
        assertFalse(Chains.drawsWorldLinks(item));
        assertTrue(Chains.drawsWorldLinks(ResourceLocation.parse("test:ordinary")));
    }
}
