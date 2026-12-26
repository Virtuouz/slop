package io.github.virtuouz.slop.bosses.egg;

import io.github.virtuouz.slop.bosses.BossTrims;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.celophane.SkyShard;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LevelEvent;
import org.jetbrains.annotations.Nullable;

/** The spawn eggs of the bosses that have one, and the creative tab of all that is theirs. */
public final class BossEggs {
    private static final Map<EntityType<?>, BossEggItem> EGGS = new LinkedHashMap<>();

    private BossEggs() {}

    /** After the bosses, which say who has an egg. */
    public static void register() {
        for (BossKind kind : Bosses.kinds()) {
            if (kind.egg() == null) {
                continue;
            }
            BossEggItem egg =
                    Registry.register(
                            BuiltInRegistries.ITEM,
                            id(kind),
                            new BossEggItem(Bosses.type(kind.name()), kind, new Item.Properties()));
            EGGS.put(Bosses.type(kind.name()), egg);
            // A dispenser keeps it.
            DispenserBlock.registerBehavior(
                    egg,
                    (source, stack) -> {
                        source.level().levelEvent(LevelEvent.SOUND_DISPENSER_FAIL, source.pos(), 0);
                        return stack;
                    });
        }
        Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                SlopBosses.id("spawn_eggs"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup." + SlopBosses.MOD_ID))
                        .icon(() -> new ItemStack(EGGS.values().iterator().next()))
                        .displayItems((parameters, output) -> {
                            EGGS.values().forEach(output::accept);
                            BossTrims.all().forEach(output::accept);
                            output.accept(SkyShard.item());
                        })
                        .build());
    }

    public static ResourceLocation id(BossKind kind) {
        return SlopBosses.id(kind.name() + "_spawn_egg");
    }

    public static Collection<BossEggItem> all() {
        return Collections.unmodifiableCollection(EGGS.values());
    }

    /** The egg of this boss, or null if it has none. */
    @Nullable
    public static ItemStack of(EntityType<?> boss) {
        BossEggItem egg = EGGS.get(boss);
        return egg == null ? null : new ItemStack(egg);
    }
}
