package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.impl.ArmorSettings;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;

/** What tooltips say about trims, on armor and on the templates. */
public final class TrimTooltip {
    private static final String KEY = "tooltip.slop_armor.trim";

    // The player's game says who looks at tooltips; a server has nobody.
    private static Supplier<Player> viewer = () -> null;

    private TrimTooltip() {}

    public static void viewer(Supplier<Player> player) {
        viewer = player;
    }

    /** What the trim of a piece of armor does, for right under its name. */
    public static List<Component> trim(ArmorTrim trim, HolderLookup.Provider registries) {
        List<Component> lines = new ArrayList<>();
        ResourceLocation id = TrimData.id(trim.pattern()).orElse(null);
        PatternData data = shown(id, registries).orElse(null);
        if (data == null) {
            return lines;
        }
        Player player = viewer.get();
        Worn worn =
                player == null
                        ? null
                        : WornTrims.of(player).stream()
                                .filter(each -> each.pattern().equals(id))
                                .findFirst()
                                .orElse(null);
        TooltipLines.detail(
                lines,
                Kind.TRIM,
                indent(describe(data, worn == null ? 1 : worn.step()), ChatFormatting.AQUA));
        steps(lines, data);
        if (worn != null) {
            TooltipLines.detail(
                    lines,
                    Kind.TRIM,
                    indent(
                            Component.translatable(KEY + ".worn", worn.pieces()),
                            ChatFormatting.DARK_GRAY));
        }
        material(lines, trim.material(), registries, worn);
        return lines;
    }

    /** What a template's pattern would do, or nothing if it is no trim's. */
    public static List<Component> template(ItemStack stack, HolderLookup.Provider registries) {
        List<Component> lines = new ArrayList<>();
        registries
                .lookup(Registries.TRIM_PATTERN)
                .flatMap(patterns ->
                        patterns.listElements()
                                .filter(pattern -> stack.is(pattern.value().templateItem().value()))
                                .findFirst())
                .flatMap(pattern -> shown(pattern.key().location(), registries))
                .ifPresent(data -> {
                    TooltipLines.title(
                            lines,
                            Kind.TRIM,
                            describe(data, 1).copy().withStyle(ChatFormatting.AQUA));
                    steps(lines, data);
                    TooltipLines.detail(
                            lines,
                            Kind.TRIM,
                            indent(
                                    Component.translatable(KEY + ".material.any"),
                                    ChatFormatting.DARK_GRAY));
                });
        return lines;
    }

    private static Optional<PatternData> shown(
            ResourceLocation id, HolderLookup.Provider registries) {
        return id == null || !ArmorSettings.shown().config().trims().allows(id)
                ? Optional.empty()
                : TrimData.pattern(registries, id);
    }

    private static void steps(List<Component> lines, PatternData data) {
        TooltipLines.detail(
                lines,
                Kind.TRIM,
                indent(
                        Component.translatable(
                                KEY + ".steps",
                                value(data, 1),
                                value(data, 2),
                                value(data, 3),
                                value(data, 4),
                                value(data, TrimRule.STEPS)),
                        ChatFormatting.DARK_GRAY));
    }

    private static void material(
            List<Component> lines,
            Holder<TrimMaterial> material,
            HolderLookup.Provider registries,
            Worn worn) {
        ResourceLocation id = TrimData.id(material).orElse(null);
        MaterialData data = id == null ? null : TrimData.material(registries, id).orElse(null);
        if (data == null) {
            return;
        }
        MutableComponent line =
                Component.translatable(
                        KEY + ".material", material.value().description(), data.when().describe());
        if (worn != null) {
            boolean helps = worn.helping().contains(id);
            line.append(" ")
                    .append(
                            Component.translatable(KEY + (helps ? ".helps" : ".waits"))
                                    .withStyle(helps ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
        TooltipLines.detail(lines, Kind.TRIM, indent(line, ChatFormatting.DARK_GRAY));
    }

    private static Component indent(Component line, ChatFormatting color) {
        return CommonComponents.space().append(line).withStyle(color);
    }

    private static Component describe(PatternData data, int step) {
        if (data.rule().isPresent()) {
            return data.rule().get().describe(step);
        }
        double strength = data.strength().get(step - 1);
        EffectData effect = data.effect().orElseThrow();
        // A sentence of its own if a language file has one, else what all effects say.
        String own = data.pattern().toLanguageKey("trim");
        return Language.getInstance().has(own)
                ? Component.translatable(own, RuleText.number(strength))
                : GearTooltip.describe(effect, strength);
    }

    private static Component value(PatternData data, int step) {
        return data.rule()
                .map(rule -> rule.value(step))
                .orElseGet(() -> Component.literal(RuleText.number(data.strength().get(step - 1))));
    }
}
