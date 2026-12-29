package io.github.virtuouz.slop.occupations.client.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MeasuredTest {
    private final Measured measured = new Measured();
    private int times;

    @BeforeAll
    static void items() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private void draw(ItemStack stack) {
        measured.of(
                stack,
                kind -> {
                    times++;
                    return Fit.BARE;
                });
    }

    @Test
    void onePieceIsMeasuredOnceHoweverOftenItIsDrawn() {
        ItemStack stack = new ItemStack(Items.IRON_HELMET);
        for (int frame = 0; frame < 100; frame++) {
            draw(stack);
        }
        assertEquals(1, times);
    }

    @Test
    void aWornPieceIsTheSameKind() {
        for (int damage = 0; damage < 100; damage++) {
            ItemStack stack = new ItemStack(Items.IRON_HELMET);
            stack.setDamageValue(damage);
            draw(stack);
        }
        assertEquals(1, times);
    }

    @Test
    void anotherLookIsAnotherKind() {
        draw(new ItemStack(Items.IRON_HELMET));
        draw(new ItemStack(Items.IRON_CHESTPLATE));
        ItemStack named = new ItemStack(Items.IRON_HELMET);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Lid"));
        draw(named);
        assertEquals(3, times);
    }
}
