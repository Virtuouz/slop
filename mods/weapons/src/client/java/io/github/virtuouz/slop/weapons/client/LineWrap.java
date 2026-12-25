package io.github.virtuouz.slop.weapons.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Breaks a long tooltip line as the player's language and font draw it. */
final class LineWrap {
    // Wide enough to keep a long tooltip short, as vanilla can't scroll one. Vanilla puts it
    // beside the pointer or else at the screen's left edge, so two thirds of the screen fit.
    private static final int WIDEST = 260;

    private LineWrap() {}

    static List<Component> wrap(Component line) {
        Minecraft game = Minecraft.getInstance();
        // The font and the window are only safe to ask on the game's own thread.
        if (!game.isSameThread()) {
            return List.of(line);
        }
        int width = Math.min(WIDEST, game.getWindow().getGuiScaledWidth() * 2 / 3);
        if (game.font.width(line) <= width) {
            return List.of(line);
        }
        String indent = line.getString().startsWith(" ") ? " " : "";
        List<Component> parts = new ArrayList<>();
        for (var text : game.font.getSplitter().splitLines(line, width, Style.EMPTY)) {
            // The first part has the line's own indent.
            MutableComponent part = Component.literal(parts.isEmpty() ? "" : indent);
            text.visit(
                    (style, run) -> {
                        part.append(Component.literal(run).withStyle(style));
                        return Optional.empty();
                    },
                    Style.EMPTY);
            parts.add(part);
        }
        return parts;
    }
}
