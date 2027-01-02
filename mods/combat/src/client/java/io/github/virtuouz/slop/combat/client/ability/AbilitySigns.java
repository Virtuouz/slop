package io.github.virtuouz.slop.combat.client.ability;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.client.AbilityKeys;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class AbilitySigns {
    private static final int INK = 0xED151117;
    private static final int BONE = 0xFFE4D6BB;
    private static final AbilitySigns[] SIGNS =
            java.util.stream.Stream.generate(AbilitySigns::new)
                    .limit(AbilityData.SLOTS)
                    .toArray(AbilitySigns[]::new);
    private static int ticks;
    private ResourceLocation last;
    private ResourceLocation texture;
    private int left;
    private int lock;
    private boolean waiting;
    private int flashUntil;
    private int refusedUntil;

    private AbilitySigns() {}

    public static void register() {
        AbilityKeys.register(
                "key.categories.slop_combat",
                slot -> {
                    var player = Minecraft.getInstance().player;
                    if (AbilityData.slot(player, slot).isEmpty()) return false;
                    if (!OwnMove.ability(
                            slot,
                            Steering.of(player.input.forwardImpulse, player.input.leftImpulse))) {
                        refused(slot);
                    }
                    return true;
                });
        ClientTickEvents.END_CLIENT_TICK.register(AbilitySigns::tick);
        HudRenderCallback.EVENT.register((graphics, delta) -> draw(graphics));
        ItemTooltipCallback.EVENT.register((stack, context, flags, lines) -> tooltip(stack, lines));
    }

    private static void tooltip(ItemStack stack, List<Component> lines) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        int number = 0;
        for (var slot : AbilityData.slots(player.registryAccess(), stack)) {
            number++;
            if (slot.isEmpty()) continue;
            var id = slot.get();
            var prefix = AbilityKeys.label(number).withStyle(ChatFormatting.GOLD);
            var skill = Abilities.skill(player.registryAccess(), id);
            if (skill.isPresent()) {
                // The item already describes this effect or gem, including its own rest.
                TooltipLines.title(
                        lines, TooltipLines.Kind.ABILITY, prefix.append(skill.get().name()));
                continue;
            }
            var ability = AbilityData.ability(player.registryAccess(), id).orElseThrow();
            String name = id.toLanguageKey("ability");
            String seconds =
                    BigDecimal.valueOf(ability.cooldown()).stripTrailingZeros().toPlainString();
            TooltipLines.title(
                    lines,
                    TooltipLines.Kind.ABILITY,
                    prefix.append(
                                    Component.translatable(
                                            "tooltip.slop_combat.ability",
                                            Component.translatableWithFallback(name, id.getPath()),
                                            seconds))
                            .withStyle(ChatFormatting.GOLD));
            TooltipLines.detail(
                    lines,
                    TooltipLines.Kind.ABILITY,
                    Component.translatableWithFallback(
                                    name + ".does", ability.sort().getSerializedName())
                            .withStyle(ChatFormatting.GRAY));
        }
    }

    static void refused(int slot) {
        SIGNS[slot - 1].refusedUntil = ticks + 5;
    }

    private static void tick(Minecraft game) {
        if (game.isPaused()) return;
        ticks++;
        var player = game.player;
        boolean show =
                player != null
                        && player.isAlive()
                        && !player.isSpectator()
                        && ClientSettings.get().showAbilities();
        var slots = show ? AbilityData.slots(player) : List.<Optional<ResourceLocation>>of();
        int lock = slots.isEmpty() ? 0 : ClientAbilities.lock(AbilityData.kind(player));
        for (int i = 0; i < SIGNS.length; i++) {
            SIGNS[i].update(i < slots.size() ? slots.get(i).orElse(null) : null, lock);
        }
    }

    private void update(ResourceLocation id, int locked) {
        if (id == null) {
            last = null;
            return;
        }
        left = ClientAbilities.left(id);
        lock = locked;
        boolean busy = left > 0 || lock > 0;
        if (!id.equals(last)) {
            last = id;
            texture = id.withPath(path -> "textures/ability/" + path + ".png");
            flashUntil = refusedUntil = 0;
        } else if (waiting && !busy) {
            flashUntil = ticks + 6;
        }
        waiting = busy;
    }

    private static void draw(GuiGraphics g) {
        var game = Minecraft.getInstance();
        if (game.options.hideGui || game.screen != null || game.getOverlay() != null) return;
        int count = 0;
        for (var sign : SIGNS) {
            if (sign.last != null) count++;
        }
        if (count == 0) return;
        int size = ClientSettings.get().abilitySize();
        int start = g.guiWidth() / 2 + 126;
        boolean column = start + count * (size + 2) > g.guiWidth() - 4;
        int index = 0;
        for (int i = 0; i < SIGNS.length; i++) {
            var sign = SIGNS[i];
            if (sign.last == null) continue;
            int x = column ? g.guiWidth() - size - 6 : start + index * (size + 2);
            int y = g.guiHeight() - size - 3 - (column ? (count - 1 - index) * (size + 2) : 0);
            sign.tile(g, i, x, y, size);
            index++;
        }
    }

    private void tile(GuiGraphics g, int index, int x, int y, int size) {
        int edge = ticks < refusedUntil ? 0xFFE8795C : ticks < flashUntil ? 0xFFFFEECB : 0xFF94836D;
        g.fill(x, y, x + size, y + size, INK);
        g.renderOutline(x, y, size, size, edge);
        var game = Minecraft.getInstance();
        if (AbilityData.RAM.equals(last) || AbilityData.WALL.equals(last)) {
            g.drawCenteredString(
                    game.font,
                    AbilityData.RAM.equals(last) ? "R" : "W",
                    x + size / 2,
                    y + size / 2 - 4,
                    BONE);
        } else if (game.getResourceManager().getResource(texture).isPresent()) {
            RenderSystem.enableBlend();
            g.blit(texture, x + 2, y + 2, 0f, 0f, size - 4, size - 4, size - 4, size - 4);
            RenderSystem.disableBlend();
        } else {
            int cx = x + size / 2, cy = y + size / 2;
            for (int row = -4; row <= 4; row++) {
                int w = (4 - Math.abs(row)) * 2 / 3;
                g.fill(cx - w, cy + row, cx + w + 1, cy + row + 1, BONE);
            }
        }
        if (left > 0) {
            int top =
                    y
                            + size
                            - 1
                            - (int) Math.ceil((size - 2.0) * left / ClientAbilities.whole(last));
            g.fill(x + 1, top, x + size - 1, y + size - 1, 0xBC090914);
            g.fill(x + 1, top, x + size - 1, top + 1, 0xFF92BFCA);
        }
        var ability = AbilityData.ability(game.player.registryAccess(), last).orElse(null);
        if (ability != null && ability.charges() > 1) {
            for (int i = 0; i < ability.charges(); i++) {
                int time =
                        ClientAbilities.waitFor(
                                io.github.virtuouz.slop.combat.impl.ability.Cooldowns.key(last, i));
                int x0 = x + 1 + (size - 2) * i / ability.charges();
                int x1 = x + (size - 2) * (i + 1) / ability.charges();
                g.fill(x0, y + 1, x1, y + 4, INK);
                int w =
                        (x1 - x0)
                                * Math.min(time, ability.cooldownTicks())
                                / Math.max(1, ability.cooldownTicks());
                g.fill(x0, y + 1, x1 - w, y + 4, time == 0 ? BONE : 0xFF92BFCA);
            }
        }
        if (ability != null && ability.killWindow() > 0 && left == 0)
            g.renderOutline(x, y, size, size, 0xFFFF4848);
        if (lock > 0) {
            int right = x + size - 2;
            g.fill(right - 8, y + 1, right + 1, y + 10, INK);
            g.renderOutline(right - 6, y + 2, 5, 5, BONE);
            g.fill(right - 7, y + 5, right, y + 9, BONE);
            g.fill(right - 4, y + 6, right - 3, y + 8, INK);
        }
        if (ticks < flashUntil && !waiting)
            g.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0x52FFE5AA);
        var binding = AbilityKeys.key(index + 1);
        String label = binding.isUnbound() ? "-" : binding.getTranslatedKeyMessage().getString();
        int width = game.font.width(label);
        float scale = Math.min(1f, (size - 3f) / Math.max(1, width));
        g.pose().pushPose();
        g.pose().translate(x + 1, y + size - 1, 0);
        g.pose().scale(scale, scale, 1);
        g.fill(0, -9, width + 1, 0, INK);
        g.drawString(game.font, label, 1, -8, 0xFFFFFFFF);
        g.pose().popPose();
    }
}
