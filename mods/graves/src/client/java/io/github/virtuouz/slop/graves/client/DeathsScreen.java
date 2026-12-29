package io.github.virtuouz.slop.graves.client;

import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.impl.CompassItem;
import io.github.virtuouz.slop.graves.impl.MenuMessages;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The menu of deaths: every grave of the player, the newest first, and apart from them the saved
 * ones. It only shows what the server told and asks for compasses.
 *
 * <p>The keys move one choice through the graves and on to the button that closes. The list follows
 * the choice, so that it needs no mouse.
 */
final class DeathsScreen extends Screen {
    private static final int WIDEST = 340;
    private static final int TALLEST = 250;
    private static final int HEADER = 28;
    private static final int FOOTER = 48;
    private static final int LINE = 10;
    private static final int TEXT_LEFT = 20;
    private static final int NARROWEST_COMPASS = 56;
    private static final int COMPASS_HEIGHT = 16;
    private static final int STEP = 24;
    private static final int AGAIN_EVERY = 100;
    private static final int UNANSWERED_EVERY = 15;
    private static final int BETWEEN_PRESSES = 12;

    private record Line(FormattedCharSequence text, int color) {}

    /**
     * A part of the list: a grave, or the words above a part when {@code entry} is null.
     *
     * @param top within the whole list
     */
    private record Row(@Nullable MenuMessages.Entry entry, List<Line> lines, int top, int height) {}

    private final boolean fromInventory;
    private final List<Row> rows = new ArrayList<>();
    // Only the rows of graves, which can be chosen.
    private final List<Row> graves = new ArrayList<>();
    @Nullable private MenuMessages.Listing listing;
    private MenuMessages.Note note = MenuMessages.Note.NONE;
    private int age;
    private int heardAt;
    private int pressedAt = -BETWEEN_PRESSES;
    private int chosen;
    @Nullable private UUID chosenGrave;
    private int scroll;
    private int whole;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private CloseButton close;

    DeathsScreen(boolean fromInventory) {
        super(Component.translatable("screen.slop_graves.title"));
        this.fromInventory = fromInventory;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(WIDEST, width - 8);
        panelHeight = Math.min(TALLEST, height - 8);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        close = addRenderableWidget(new CloseButton(width / 2 - 40, top + panelHeight - 22));
        layout();
        choose(chosen, false);
        follow();
        if (listing == null) {
            ask();
        }
    }

    private void ask() {
        ClientPlayNetworking.send(new MenuMessages.Ask());
    }

    void told(MenuMessages.Listing told) {
        boolean first = listing == null;
        listing = told;
        heardAt = age;
        if (told.note() != MenuMessages.Note.NONE) {
            note = told.note();
            say(noteText());
        }
        layout();
        // The choice stays on its grave, wherever that is now.
        for (int i = 0; i < graves.size(); i++) {
            if (graves.get(i).entry().grave().equals(chosenGrave)) {
                chosen = i;
            }
        }
        choose(Math.min(chosen, graves.size()), first);
    }

    @Override
    public void tick() {
        age++;
        if (age % (listing == null ? UNANSWERED_EVERY : AGAIN_EVERY) == 0) {
            ask();
        }
        // The times and the distances change.
        if (age % 10 == 0 && listing != null) {
            layout();
        }
    }

    private int listTop() {
        return top + HEADER;
    }

    private int listHeight() {
        return panelHeight - HEADER - FOOTER;
    }

    private int listWidth() {
        // The scroll bar has its place beside the rows.
        return panelWidth - 16;
    }

    private void layout() {
        rows.clear();
        graves.clear();
        whole = 0;
        if (listing == null) {
            return;
        }
        List<MenuMessages.Entry> waiting =
                listing.entries().stream().filter(one -> one.state() != Grave.State.SAVED).toList();
        List<MenuMessages.Entry> saved =
                listing.entries().stream().filter(one -> one.state() == Grave.State.SAVED).toList();
        if (!waiting.isEmpty()) {
            heading("screen.slop_graves.waiting", null, Palette.PALE);
            waiting.forEach(this::grave);
        }
        if (!saved.isEmpty()) {
            heading("screen.slop_graves.saved", "screen.slop_graves.saved_hint", Palette.GOLD);
            saved.forEach(this::grave);
        }
        if (listing.more() > 0) {
            List<Line> lines = new ArrayList<>();
            wrap(
                    lines,
                    Component.translatable("screen.slop_graves.hidden", listing.more()),
                    listWidth() - 8,
                    Palette.MUTED);
            add(null, lines, lines.size() * LINE + 4);
        }
        scroll = Mth.clamp(scroll, 0, Math.max(0, whole - listHeight()));
    }

    private void heading(String title, @Nullable String hint, int color) {
        List<Line> lines = new ArrayList<>();
        wrap(lines, Component.translatable(title), listWidth() - 8, color);
        if (hint != null) {
            wrap(lines, Component.translatable(hint), listWidth() - 8, Palette.MUTED);
        }
        add(null, lines, lines.size() * LINE + 5);
    }

    private void grave(MenuMessages.Entry entry) {
        int room = listWidth() - TEXT_LEFT - 6;
        if (entry.state() != Grave.State.SAVED) {
            room -= compassWidth() + 4;
        }
        List<Line> lines = new ArrayList<>();
        wrap(lines, entry.cause(), room, Palette.BONE);
        wrap(lines, place(entry), room, Palette.MUTED);
        Component away = away(entry);
        if (away != null) {
            wrap(lines, away, room, Palette.MUTED);
        }
        wrap(lines, time(entry), room, color(entry));
        add(entry, lines, Math.max(Flame.HEIGHT + 8, lines.size() * LINE + 7));
        graves.add(rows.getLast());
    }

    private void add(@Nullable MenuMessages.Entry entry, List<Line> lines, int height) {
        rows.add(new Row(entry, lines, whole, height));
        whole += height + 2;
    }

    private void wrap(List<Line> lines, Component text, int room, int color) {
        font.split(text, room).forEach(part -> lines.add(new Line(part, color)));
    }

    private static Component place(MenuMessages.Entry entry) {
        return Component.translatable(
                "screen.slop_graves.place",
                CompassItem.dimension(entry.level()),
                entry.at().getX(),
                entry.at().getY(),
                entry.at().getZ());
    }

    @Nullable
    private Component away(MenuMessages.Entry entry) {
        // A saved grave is not out there any more, so there is no way to it.
        if (entry.state() == Grave.State.SAVED
                || minecraft.player == null
                || minecraft.player.level().dimension() != entry.level()) {
            return null;
        }
        return Component.translatable(
                "screen.slop_graves.away",
                Math.round(Math.sqrt(minecraft.player.distanceToSqr(entry.at().getCenter()))));
    }

    private int seconds(MenuMessages.Entry entry) {
        return Math.max(0, entry.seconds() - (age - heardAt) / 20);
    }

    private Component time(MenuMessages.Entry entry) {
        return switch (entry.state()) {
            case STANDING -> {
                int seconds = seconds(entry);
                // At nothing it waits for a moment until the server has judged it.
                if (seconds == 0) {
                    yield Component.translatable("screen.slop_graves.up");
                }
                yield Component.translatable(
                        "screen.slop_graves.left",
                        seconds / 60 + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60);
            }
            case DUE -> Component.translatable("screen.slop_graves.due");
            case SAVED -> Component.translatable("screen.slop_graves.kept");
        };
    }

    private static int color(MenuMessages.Entry entry) {
        return switch (entry.state()) {
            case STANDING -> Palette.PALE;
            case DUE -> Palette.BLOOD;
            case SAVED -> Palette.GOLD;
        };
    }

    private Component noteText() {
        return Component.translatable(
                "screen.slop_graves.note." + note.name().toLowerCase(java.util.Locale.ROOT));
    }

    private void say(Component text) {
        minecraft.getNarrator().sayNow(text);
    }

    /** The graves, and after the last one the button that closes. */
    private void choose(int to, boolean aloud) {
        int before = chosen;
        chosen = Mth.clamp(to, 0, graves.size());
        boolean onClose = chosen == graves.size();
        setFocused(onClose && listing != null ? close : null);
        chosenGrave = onClose ? null : graves.get(chosen).entry().grave();
        if (!onClose && (aloud || before != chosen)) {
            follow();
            MenuMessages.Entry entry = graves.get(chosen).entry();
            say(CommonComponents.joinForNarration(entry.cause(), place(entry), time(entry)));
        }
    }

    /** Scrolls until the chosen grave is seen, with the words above it if there is room. */
    private void follow() {
        if (chosen >= graves.size()) {
            return;
        }
        Row row = graves.get(chosen);
        int index = rows.indexOf(row);
        int from = row.top();
        if (index > 0 && rows.get(index - 1).entry() == null) {
            from = rows.get(index - 1).top();
        }
        int end = row.top() + row.height();
        if (from < scroll) {
            scroll = from;
        }
        if (end > scroll + listHeight()) {
            scroll = Math.min(row.top(), end - listHeight());
        }
        scroll = Mth.clamp(scroll, 0, Math.max(0, whole - listHeight()));
    }

    private void press(MenuMessages.Entry entry) {
        if (entry.state() == Grave.State.SAVED || age - pressedAt < BETWEEN_PRESSES) {
            return;
        }
        pressedAt = age;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        ClientPlayNetworking.send(new MenuMessages.Again(entry.grave()));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        int page = Math.max(1, listHeight() / 50);
        switch (key) {
            case GLFW.GLFW_KEY_UP -> choose(chosen - 1, false);
            case GLFW.GLFW_KEY_DOWN -> choose(chosen + 1, false);
            case GLFW.GLFW_KEY_PAGE_UP -> choose(chosen - page, false);
            case GLFW.GLFW_KEY_PAGE_DOWN ->
                    choose(Math.min(chosen + page, graves.size() - 1), false);
            case GLFW.GLFW_KEY_HOME -> choose(0, false);
            case GLFW.GLFW_KEY_END -> choose(graves.size() - 1, false);
            case GLFW.GLFW_KEY_TAB -> {
                int to = chosen + (hasShiftDown() ? -1 : 1);
                choose(Math.floorMod(to, graves.size() + 1), false);
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (chosen < graves.size()) {
                    press(graves.get(chosen).entry());
                } else {
                    onClose();
                }
            }
            default -> {
                if (DeathsMenu.KEY.matches(key, scan)
                        || minecraft.options.keyInventory.matches(key, scan)) {
                    onClose();
                    return true;
                }
                return super.keyPressed(key, scan, modifiers);
            }
        }
        return true;
    }

    /** As wide as the word needs in the player's language. */
    private int compassWidth() {
        return Math.max(
                NARROWEST_COMPASS,
                font.width(Component.translatable("screen.slop_graves.compass")) + 10);
    }

    private int compassLeft() {
        return left + 6 + listWidth() - compassWidth() - 4;
    }

    /** The row under the mouse, if it is a grave. */
    @Nullable
    private Row under(double x, double y) {
        if (x < left + 6
                || x >= left + 6 + listWidth()
                || y < listTop()
                || y >= listTop() + listHeight()) {
            return null;
        }
        double within = y - listTop() + scroll;
        return graves.stream()
                .filter(row -> within >= row.top() && within < row.top() + row.height())
                .findFirst()
                .orElse(null);
    }

    private boolean onCompass(Row row, double x, double y) {
        int from = listTop() + row.top() - scroll + (row.height() - COMPASS_HEIGHT) / 2;
        return row.entry().state() != Grave.State.SAVED
                && x >= compassLeft()
                && x < compassLeft() + compassWidth()
                && y >= from
                && y < from + COMPASS_HEIGHT;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        Row row = under(x, y);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && row != null) {
            boolean compass = onCompass(row, x, y);
            choose(graves.indexOf(row), false);
            if (compass) {
                press(row.entry());
            }
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scroll =
                Mth.clamp(
                        scroll - (int) Math.round(vertical * STEP),
                        0,
                        Math.max(0, whole - listHeight()));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(
                fromInventory && minecraft.player != null
                        ? new InventoryScreen(minecraft.player)
                        : null);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fillGradient(0, 0, width, height, 0x90060807, 0xD0040404);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, Palette.BACK);
        graphics.renderOutline(left, top, panelWidth, panelHeight, Palette.EDGE);
        graphics.renderOutline(left + 2, top + 2, panelWidth - 4, panelHeight - 4, Palette.DEEP);
        graphics.fill(
                left + 6, top + HEADER - 4, left + panelWidth - 6, top + HEADER - 3, Palette.DEEP);
        graphics.fill(
                left + 6,
                listTop() + listHeight() + 2,
                left + panelWidth - 6,
                listTop() + listHeight() + 3,
                Palette.DEEP);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, title, width / 2, top + 10, Palette.BONE);
        int beside = font.width(title) / 2 + 8;
        Flame.draw(graphics, width / 2 - beside - Flame.WIDTH, top + 6, Flame.Kind.PALE, 0);
        Flame.draw(graphics, width / 2 + beside, top + 6, Flame.Kind.PALE, 4);
        if (listing == null || listing.entries().isEmpty()) {
            centered(
                    graphics,
                    Component.translatable(
                            listing == null
                                    ? "screen.slop_graves.asking"
                                    : "screen.slop_graves.none"),
                    listTop() + listHeight() / 2 - LINE,
                    Palette.MUTED);
        }
        list(graphics, mouseX, mouseY);
        if (note != MenuMessages.Note.NONE) {
            footer(
                    graphics,
                    noteText(),
                    note == MenuMessages.Note.GIVEN ? Palette.PALE : Palette.BLOOD);
        } else if (!graves.isEmpty()) {
            footer(graphics, Component.translatable("screen.slop_graves.keys"), Palette.MUTED);
        }
        Row row = under(mouseX, mouseY);
        if (row != null && onCompass(row, mouseX, mouseY)) {
            graphics.renderTooltip(
                    font,
                    font.split(
                            Component.translatable("screen.slop_graves.compass_hint"),
                            Math.min(180, width / 2)),
                    mouseX,
                    mouseY);
        }
    }

    private void centered(GuiGraphics graphics, Component text, int y, int color) {
        for (FormattedCharSequence line : font.split(text, panelWidth - 24)) {
            graphics.drawCenteredString(font, line, width / 2, y, color);
            y += LINE;
        }
    }

    private void footer(GuiGraphics graphics, Component text, int color) {
        // At most two lines fit between the list and the button.
        int lines = Math.min(2, font.split(text, panelWidth - 24).size());
        centered(graphics, text, top + panelHeight - 33 - (lines - 1) * 5, color);
    }

    private void list(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + 6;
        graphics.enableScissor(x, listTop(), x + listWidth() + 6, listTop() + listHeight());
        for (Row row : rows) {
            int y = listTop() + row.top() - scroll;
            if (y + row.height() < listTop() || y > listTop() + listHeight()) {
                continue;
            }
            if (row.entry() == null) {
                text(graphics, row.lines(), x + 4, y + 3);
                continue;
            }
            boolean picked = chosen < graves.size() && graves.get(chosen) == row;
            graphics.fill(
                    x, y, x + listWidth(), y + row.height(), picked ? Palette.CHOSEN : Palette.ROW);
            if (picked) {
                graphics.renderOutline(x, y, listWidth(), row.height(), color(row.entry()));
            }
            Flame.draw(
                    graphics,
                    x + 6,
                    y + (row.height() - Flame.HEIGHT) / 2,
                    switch (row.entry().state()) {
                        case STANDING -> Flame.Kind.PALE;
                        case DUE -> Flame.Kind.ASH;
                        case SAVED -> Flame.Kind.GOLD;
                    },
                    graves.indexOf(row) + 2);
            text(graphics, row.lines(), x + TEXT_LEFT, y + 4);
            if (row.entry().state() != Grave.State.SAVED) {
                compass(
                        graphics,
                        row,
                        y + (row.height() - COMPASS_HEIGHT) / 2,
                        onCompass(row, mouseX, mouseY) || picked);
            }
        }
        graphics.disableScissor();
        if (whole > listHeight()) {
            int bar = Math.max(12, listHeight() * listHeight() / whole);
            int from = listTop() + (listHeight() - bar) * scroll / (whole - listHeight());
            int at = x + listWidth() + 2;
            graphics.fill(at, listTop(), at + 3, listTop() + listHeight(), Palette.DEEP);
            graphics.fill(at, from, at + 3, from + bar, Palette.EDGE);
        }
    }

    private void text(GuiGraphics graphics, List<Line> lines, int x, int y) {
        for (Line line : lines) {
            graphics.drawString(font, line.text(), x, y, line.color(), false);
            y += LINE;
        }
    }

    private void compass(GuiGraphics graphics, Row row, int y, boolean lit) {
        int x = compassLeft();
        int wide = compassWidth();
        graphics.fill(x, y, x + wide, y + COMPASS_HEIGHT, Palette.BACK);
        graphics.renderOutline(x, y, wide, COMPASS_HEIGHT, lit ? Palette.BONE : Palette.EDGE);
        graphics.drawCenteredString(
                font,
                Component.translatable("screen.slop_graves.compass"),
                x + wide / 2,
                y + 4,
                lit ? Palette.BONE : Palette.MUTED);
    }

    private final class CloseButton extends AbstractButton {
        CloseButton(int x, int y) {
            super(x, y, 80, COMPASS_HEIGHT, CommonComponents.GUI_DONE);
        }

        @Override
        public void onPress() {
            onClose();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            graphics.fill(getX(), getY(), getX() + width, getY() + height, Palette.ROW);
            graphics.renderOutline(
                    getX(),
                    getY(),
                    width,
                    height,
                    isHoveredOrFocused() ? Palette.BONE : Palette.EDGE);
            graphics.drawCenteredString(
                    font, getMessage(), getX() + width / 2, getY() + 4, Palette.BONE);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
