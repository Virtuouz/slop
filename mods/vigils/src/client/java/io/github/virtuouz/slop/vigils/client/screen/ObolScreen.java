package io.github.virtuouz.slop.vigils.client.screen;

import io.github.virtuouz.slop.vigils.journey.Journeys;
import io.github.virtuouz.slop.vigils.obol.ObolMessages;
import io.github.virtuouz.slop.vigils.obol.ObolMessages.Everybody;
import io.github.virtuouz.slop.vigils.obol.ObolMessages.Other;
import io.github.virtuouz.slop.vigils.obol.ObolMessages.State;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** The coin's window: to whom, who is a companion, and whether others may ask. */
public final class ObolScreen extends Screen {
    private static final int WIDTH = 220;
    private static final int HEIGHT = 188;
    private static final int EDGE = 9;
    private static final int ROWS = 6;
    private static final int ROW = 18;
    private static final int LIST_Y = 28;
    private static final int LIST_WIDTH = WIDTH - 2 * EDGE;
    private static final int SAYS_Y = LIST_Y + ROWS * ROW + 4;
    private static final int STRIKE = 12;
    private static final int LOOKS_EVERY = 40;

    private static final int TEXT = 0xE0D8C8;
    private static final int DIM = 0x8E877B;
    private static final int GONE = 0x6A625A;
    private static final int COMPANION = 0x9DB4DC;
    private static final int WARNING = 0xFF6A5A;

    private Everybody all;
    private List<Other> shown = List.of();
    private @Nullable UUID picked;
    private int scroll;
    private int rest;
    private int ticks;
    private Component says = Component.empty();

    private EditBox search;
    private Button askable;
    private Button go;

    private ObolScreen(Everybody all) {
        super(line("screen"));
        this.all = all;
        rest = all.restTicks();
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                Everybody.TYPE,
                (all, context) -> {
                    Minecraft game = context.client();
                    if (game.screen instanceof ObolScreen open) {
                        open.show(all);
                    } else if (all.opens() && game.screen == null) {
                        game.setScreen(new ObolScreen(all));
                    }
                });
    }

    private static Component line(String key) {
        return Component.translatable("slop_vigils.obol." + key);
    }

    /** What the server answers to a wish. */
    void says(Component what) {
        says = what;
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    @Override
    protected void init() {
        String sought = search == null ? "" : search.getValue();
        search =
                new EditBox(
                        font,
                        left() + WIDTH - EDGE - 100,
                        top() + 9,
                        100,
                        14,
                        Component.translatable("slop_vigils.screen.search"));
        search.setHint(search.getMessage().copy().withStyle(ChatFormatting.DARK_GRAY));
        search.setValue(sought);
        search.setResponder(text -> {
            scroll = 0;
            sort();
        });
        addRenderableWidget(search);
        askable =
                addRenderableWidget(
                        Button.builder(
                                        Component.empty(),
                                        button ->
                                                ClientPlayNetworking.send(
                                                        new ObolMessages.Askable(!all.askable())))
                                .bounds(left() + EDGE, top() + HEIGHT - EDGE - 18, 116, 18)
                                .tooltip(Tooltip.create(line("screen.askable.about")))
                                .build());
        go =
                addRenderableWidget(
                        Button.builder(Component.empty(), button -> go())
                                .bounds(
                                        left() + WIDTH - EDGE - 80,
                                        top() + HEIGHT - EDGE - 18,
                                        80,
                                        18)
                                .build());
        sort();
    }

    @Override
    protected void setInitialFocus() {
        // Nothing: the list comes first.
    }

    private void show(Everybody fresh) {
        all = fresh;
        rest = fresh.restTicks();
        sort();
    }

    private void sort() {
        String sought = search.getValue().strip().toLowerCase(Locale.ROOT);
        List<Other> found = new ArrayList<>(all.others());
        found.removeIf(other -> !other.name().toLowerCase(Locale.ROOT).contains(sought));
        found.sort(
                Comparator.comparing((Other other) -> other.state() == State.AWAY)
                        .thenComparing(other -> other.state() != State.COMPANION)
                        .thenComparing(other -> other.name().toLowerCase(Locale.ROOT)));
        shown = found;
        if (picked() == null) {
            picked = null;
        }
        scroll(0);
        buttons();
    }

    private void scroll(int by) {
        scroll = Math.clamp(scroll + by, 0, Math.max(0, shown.size() - ROWS));
    }

    private @Nullable Other picked() {
        return shown.stream().filter(other -> other.id().equals(picked)).findFirst().orElse(null);
    }

    private void buttons() {
        askable.setMessage(line(all.askable() ? "screen.askable" : "screen.not_askable"));
        Other other = picked();
        boolean companion = other != null && other.state() == State.COMPANION;
        go.active = rest <= 0 && (companion || other != null && other.state() == State.ASK);
        go.setMessage(
                rest > 0
                        ? Component.translatable("slop_vigils.screen.rest", Journeys.clock(rest))
                        : line(companion ? "screen.go" : "screen.ask"));
    }

    private void go() {
        if (go.active && picked != null) {
            says = Component.empty();
            ClientPlayNetworking.send(new ObolMessages.Ask(picked));
        }
    }

    @Override
    public void tick() {
        if (rest > 0) {
            rest--;
            buttons();
        }
        if (++ticks % LOOKS_EVERY == 0) {
            ClientPlayNetworking.send(new ObolMessages.Look());
        }
        if (minecraft.player == null || !minecraft.player.isAlive()) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)
                && !(getFocused() instanceof Button)) {
            go();
            return true;
        }
        if ((key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) && !shown.isEmpty()) {
            Other now = picked();
            int by = key == GLFW.GLFW_KEY_DOWN ? 1 : -1;
            int next = now == null ? 0 : Math.clamp(shown.indexOf(now) + by, 0, shown.size() - 1);
            picked = shown.get(next).id();
            scroll = Math.clamp(scroll, Math.max(0, next - ROWS + 1), next);
            buttons();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double down) {
        scroll(-(int) Math.signum(down));
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) {
            return true;
        }
        setFocused(null);
        Other other = button == 0 ? at(x, y) : null;
        if (other == null) {
            return false;
        }
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        if (isCompanion(other) && isOverStrike(x)) {
            ClientPlayNetworking.send(new ObolMessages.Part(other.id()));
        } else if (other.id().equals(picked)) {
            go();
        } else {
            picked = other.id();
            says = Component.empty();
            buttons();
        }
        return true;
    }

    private @Nullable Other at(double x, double y) {
        double row = (y - top() - LIST_Y) / ROW;
        boolean over =
                x >= left() + EDGE && x < left() + EDGE + LIST_WIDTH && row >= 0 && row < ROWS;
        int index = (int) row + scroll;
        return over && index < shown.size() ? shown.get(index) : null;
    }

    private static boolean isCompanion(Other other) {
        return other.state() == State.COMPANION || other.state() == State.AWAY;
    }

    private int strikeX() {
        return left() + EDGE + LIST_WIDTH - 6 - STRIKE;
    }

    private boolean isOverStrike(double x) {
        return x >= strikeX() && x < strikeX() + STRIKE;
    }

    // What it looks like

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderTransparentBackground(graphics);
        int x = left();
        int y = top();
        Panel.draw(graphics, x, y, WIDTH, HEIGHT);
        x += EDGE;
        graphics.fill(x, y + LIST_Y, x + LIST_WIDTH, y + LIST_Y + ROWS * ROW, Panel.HOLE);
        graphics.fill(x, y + SAYS_Y, x + LIST_WIDTH, y + SAYS_Y + 15, Panel.HOLE);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        int x = left() + EDGE;
        int y = top();
        graphics.drawString(font, title, x, y + 12, TEXT);
        if (shown.isEmpty()) {
            Component none = line("screen.none");
            graphics.drawCenteredString(font, none, x + LIST_WIDTH / 2, y + LIST_Y + 48, DIM);
        }
        Other pointed = at(mouseX, mouseY);
        for (int i = 0; i < ROWS && scroll + i < shown.size(); i++) {
            Other other = shown.get(scroll + i);
            row(graphics, other, x, y + LIST_Y + i * ROW, other == pointed, mouseX);
        }
        if (shown.size() > ROWS) {
            int high = ROWS * ROW * ROWS / shown.size();
            int down = (ROWS * ROW - high) * scroll / (shown.size() - ROWS);
            int right = x + LIST_WIDTH;
            graphics.fill(
                    right - 3, y + LIST_Y + down, right, y + LIST_Y + down + high, 0xFF726D64);
        }
        boolean said = !says.getString().isEmpty();
        Component below = said ? says : shown.isEmpty() ? says : line("screen.choose");
        if (said || picked == null) {
            graphics.enableScissor(x, y + SAYS_Y, x + LIST_WIDTH, y + SAYS_Y + 15);
            graphics.drawString(font, below, x + 4, y + SAYS_Y + 4, said ? WARNING : TEXT);
            graphics.disableScissor();
        }
        if (pointed != null && isCompanion(pointed) && isOverStrike(mouseX)) {
            graphics.renderTooltip(font, line("screen.part"), mouseX, mouseY);
        } else if (said
                && font.width(says) > LIST_WIDTH - 8
                && mouseX >= x
                && mouseX < x + LIST_WIDTH
                && mouseY >= y + SAYS_Y
                && mouseY < y + SAYS_Y + 15) {
            graphics.renderTooltip(font, font.split(says, 200), mouseX, mouseY);
        }
    }

    private void row(GuiGraphics graphics, Other other, int x, int y, boolean pointed, int mouseX) {
        int wide = LIST_WIDTH - (shown.size() > ROWS ? 4 : 0);
        if (other.id().equals(picked)) {
            graphics.fill(x, y, x + wide, y + ROW, 0xFF1E2738);
            graphics.fill(x, y, x + 1, y + ROW, 0xFF7088B4);
        } else if (pointed) {
            graphics.fill(x, y, x + wide, y + ROW, 0xFF262120);
        }
        PlayerFaceRenderer.draw(graphics, skin(other.id()), x + 4, y + 3, 12);
        boolean reachable = other.state() == State.ASK || other.state() == State.COMPANION;
        graphics.drawString(font, other.name(), x + 21, y + 5, reachable ? TEXT : GONE, false);
        boolean strikes = isCompanion(other);
        if (other.state() != State.ASK) {
            Component state = line("state." + other.state().name().toLowerCase(Locale.ROOT));
            int right = x + LIST_WIDTH - 8 - (strikes ? STRIKE : 0);
            int color = other.state() == State.COMPANION ? COMPANION : DIM;
            graphics.drawString(font, state, right - font.width(state), y + 5, color, false);
        }
        if (strikes) {
            boolean on = pointed && isOverStrike(mouseX);
            graphics.drawString(font, "x", strikeX() + 4, y + 4, on ? WARNING : DIM, false);
        }
    }

    static PlayerSkin skin(UUID id) {
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(id);
        return info == null ? DefaultPlayerSkin.get(id) : info.getSkin();
    }
}
