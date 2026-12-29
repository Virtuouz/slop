package io.github.virtuouz.slop.armor.impl.shell;

import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines.Kind;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What a piece of our own armor says about its lining, its material and its set. */
public final class ShellTooltip {
    private ShellTooltip() {}

    /**
     * @param viewer whose pieces are counted, or null
     * @param engine whether there is a combat engine
     */
    public static void add(
            List<Component> lines,
            ItemStack stack,
            HolderLookup.Provider registries,
            Player viewer,
            boolean engine) {
        if (!(stack.getItem() instanceof ShellArmor)) {
            return;
        }
        Fit fit = ShellArmor.fit(stack);
        Optional<Lining> lining = fit.lining().flatMap(id -> Shells.lining(registries, id));
        if (lining.isPresent()) {
            TooltipLines.title(
                    lines,
                    Kind.PARTS,
                    Component.translatable(
                                    "tooltip.slop_armor.lining",
                                    Refit.lining(fit.lining().orElseThrow()))
                            .withStyle(ChatFormatting.GRAY));
            TooltipLines.detail(
                    lines,
                    Kind.PARTS,
                    Component.literal(" ")
                            .append(lining.get().about(lining.get().amount()))
                            .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            TooltipLines.title(
                    lines,
                    Kind.PARTS,
                    Component.translatable("tooltip.slop_armor.no_lining")
                            .withStyle(ChatFormatting.DARK_GRAY));
        }
        TradeText.blocks(Shells.trade(registries, fit), engine)
                .forEach(line -> TooltipLines.detail(lines, Kind.PARTS, line));
        if (fit.shell().isEmpty()) {
            return;
        }
        ResourceLocation id = fit.shell().get();
        int worn = viewer == null ? 0 : Shells.worn(viewer).getOrDefault(id, 0);
        Shells.shell(registries, id)
                .ifPresent(shell -> {
                    shell.two().ifPresent(bonus -> bonus(lines, bonus, worn, 2));
                    shell.four().ifPresent(bonus -> bonus(lines, bonus, worn, 4));
                });
    }

    private static void bonus(List<Component> lines, Bonus bonus, int worn, int pieces) {
        TooltipLines.title(
                lines,
                Kind.SET,
                Component.translatable(
                                "tooltip.slop_armor.pieces",
                                Math.min(worn, pieces),
                                pieces,
                                bonus.title())
                        .withStyle(worn >= pieces ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        TooltipLines.detail(
                lines,
                Kind.SET,
                Component.literal(" ").append(bonus.about()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
