package io.github.virtuouz.slop.bosses;

import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SmithingTemplateItem;

/**
 * The templates of the bosses' armor trims. They are trims like the game's own, so on their own
 * they are only a look; Slop Armor finds the patterns by name and gives each something it does.
 */
public final class BossTrims {
    /** Who has a trim. */
    public static final Set<String> BOSSES =
            Set.of("aveline", "morwenna", "celophane", "ondine", "frater", "bula");

    private static final Map<String, Item> TEMPLATES = new LinkedHashMap<>();

    private BossTrims() {}

    public static void register() {
        for (BossKind kind : Bosses.kinds()) {
            if (BOSSES.contains(kind.name())) {
                TEMPLATES.put(
                        kind.name(),
                        Registry.register(
                                BuiltInRegistries.ITEM,
                                template(kind.name()),
                                SmithingTemplateItem.createArmorTrimTemplate(
                                        SlopBosses.id(kind.name()))));
            }
        }
    }

    public static ResourceLocation template(String boss) {
        return SlopBosses.id(boss + "_armor_trim_smithing_template");
    }

    /** In the order of the bosses. */
    public static Collection<Item> all() {
        return Collections.unmodifiableCollection(TEMPLATES.values());
    }
}
