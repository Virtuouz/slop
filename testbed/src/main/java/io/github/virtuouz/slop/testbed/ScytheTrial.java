package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** The server spends the ability cooldown. The held item carries its grip to observers. */
public final class ScytheTrial implements ModInitializer {
    private static final ResourceLocation SWITCH = ResourceLocation.parse("sketch:grip");
    private static final String WIDE = "sketch:wide";

    static boolean wide(ItemStack held) {
        return held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag()
                .getBoolean(WIDE);
    }

    @Override
    public void onInitialize() {
        var skills =
                List.of(
                        ResourceLocation.parse("sketch:harvest"),
                        ResourceLocation.parse("sketch:halo"));
        Abilities.own(
                Abilities.NAMED,
                (data, stack) ->
                        Movesets.of(data, stack)
                                        .filter(m -> m.id().toString().equals("sketch:scythe"))
                                        .isPresent()
                                ? skills
                                : List.of());
        CombatSignals.ABILITY.register((player, id) -> {
            if (!id.equals(SWITCH)) return;
            var held = player.getMainHandItem();
            if (Movesets.of(player.registryAccess(), held)
                    .filter(m -> m.id().toString().equals("sketch:scythe"))
                    .isEmpty()) return;
            boolean wide = wide(held);
            CustomData.update(
                    DataComponents.CUSTOM_DATA,
                    held,
                    tag -> {
                        if (wide) tag.remove(WIDE);
                        else tag.putBoolean(WIDE, true);
                    });
        });
    }
}
