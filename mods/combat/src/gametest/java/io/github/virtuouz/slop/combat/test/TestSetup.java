package io.github.virtuouz.slop.combat.test;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Actions;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** What the tests' files need before the world reads them: an action that only notes its call. */
public final class TestSetup implements ModInitializer {
    static final List<String> NOTED = new ArrayList<>();

    private static final ResourceLocation NOTE =
            ResourceLocation.fromNamespaceAndPath("slop_combat_test", "note");

    private record Note() implements Action {
        @Override
        public ResourceLocation type() {
            return NOTE;
        }

        @Override
        public void run(EffectContext context) {
            NOTED.add(
                    context.owner().getUUID()
                            + " "
                            + context.target().map(Entity::getUUID).orElse(null)
                            + " "
                            + context.effect()
                            + " "
                            + context.event()
                            + " "
                            + context.strength());
        }
    }

    @Override
    public void onInitialize() {
        Actions.register(NOTE, MapCodec.unit(new Note()));
    }
}
