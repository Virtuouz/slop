package io.github.virtuouz.slop.vigils.client.screen;

import io.github.virtuouz.slop.vigils.client.Noise;
import io.github.virtuouz.slop.vigils.client.fire.FlameIcon;
import io.github.virtuouz.slop.vigils.fire.Fire;
import io.github.virtuouz.slop.vigils.net.Messages;
import io.github.virtuouz.slop.vigils.net.Messages.Entry;
import io.github.virtuouz.slop.vigils.net.Messages.State;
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
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** At a fire: where one can go, and for its owner what it is called and who may use it. */
public final class VigilScreen extends Screen {
    private static final int WIDTH = 256;
    private static final int HEIGHT = 222;
    private static final int EDGE = 9;
    private static final int ROWS = 7;
    private static final int ROW = 18;
    private static final int LIST_Y = 45;
    private static final int LIST_WIDTH = WIDTH - 2 * EDGE;
    private static final int SAYS_Y = LIST_Y + ROWS * ROW + 4;
    private static final int BAR = 4;
    private static final int STRIKE = 12;

    private static final int TEXT = 0xE0D8C8;
    private static final int DIM = 0x8E877B;
    private static final int GONE = 0x6A625A;
    private static final int WARNING = 0xFF6A5A;
    private static final int PANEL = 0xFF2A2827;
    private static final int HOLE = 0xFF14100F;
    private static final int[] FRAME = {0x403D39, 0x4A4641, 0x58544D, 0x4F4B45};

    private static Component line(String key, Object... values) {
        return Component.translatable("slop_vigils.screen." + key, values);
    }

    private Messages.FireList list;
    private List<Entry> shown = List.of();
    private @Nullable UUID picked;
    private int scroll;
    private boolean drags;
    private int rest;
    private Component says = Component.empty();
    private boolean warns;
    private String savedName;

    private EditBox name;
    private EditBox search;
    private Button lock;
    private Button guests;
    private Button travel;

    private VigilScreen(Messages.FireList list) {
        super(title(list.here()));
        this.list = list;
        rest = list.restTicks();
        savedName = list.here().name();
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.FireList.TYPE,
                (list, context) -> {
                    Minecraft game = context.client();
                    if (game.screen instanceof VigilScreen open
                            && open.list.here().id().equals(list.here().id())) {
                        open.show(list);
                    } else if (list.opens() && game.screen == null) {
                        game.setScreen(new VigilScreen(list));
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.Told.TYPE,
                (told, context) -> {
                    if (context.client().screen instanceof VigilScreen open) {
                        open.says = told.what();
                        open.warns = true;
                    } else {
                        context.player().displayClientMessage(told.what(), true);
                    }
                });
    }

    private static Component title(Entry entry) {
        return Fire.title(entry.name(), entry.ownerName());
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    @Override
    protected void init() {
        String typed = name == null ? list.here().name() : name.getValue();
        String sought = search == null ? "" : search.getValue();
        name = new EditBox(font, left() + EDGE, top() + 8, LIST_WIDTH - 72, 16, line("name"));
        name.setMaxLength(Fire.LONGEST_NAME);
        name.setValue(typed);
        name.setHint(line("name").copy().withStyle(ChatFormatting.DARK_GRAY));
        lock =
                Button.builder(Component.empty(), button -> change(!list.open()))
                        .bounds(left() + WIDTH - EDGE - 68, top() + 8, 68, 16)
                        .build();
        if (list.here().mine()) {
            addRenderableWidget(name);
            addRenderableWidget(lock);
        }
        guests =
                Button.builder(
                                Component.empty(),
                                button ->
                                        ClientPlayNetworking.send(
                                                new Messages.SendGuestsAway(list.here().id())))
                        .bounds(left() + WIDTH - EDGE - 68, top() + 27, 68, 16)
                        .tooltip(Tooltip.create(line("guests_away")))
                        .build();
        if (hasGuests()) {
            addRenderableWidget(guests);
        }
        search =
                new EditBox(
                        font,
                        left() + EDGE,
                        top() + 28,
                        hasGuests() ? 104 : 130,
                        14,
                        line("search"));
        search.setMaxLength(Fire.LONGEST_NAME);
        search.setHint(line("search").copy().withStyle(ChatFormatting.DARK_GRAY));
        search.setValue(sought);
        search.setResponder(text -> {
            scroll = 0;
            sort();
        });
        addRenderableWidget(search);
        travel =
                addRenderableWidget(
                        Button.builder(line("travel"), button -> go())
                                .bounds(
                                        left() + WIDTH - EDGE - 80,
                                        top() + HEIGHT - EDGE - 16,
                                        80,
                                        18)
                                .build());
        sort();
    }

    @Override
    protected void setInitialFocus() {
        // Nothing, so that no letter lands in a name by accident.
    }

    /** Whether the player has a say in who may use this fire while it is private. */
    private boolean hasGuests() {
        return list.guests() != Messages.FireList.NO_GUESTS;
    }

    private void show(Messages.FireList fresh) {
        list = fresh;
        rest = fresh.restTicks();
        // What the server made of it, unless something new is being typed.
        if (!name.isFocused()) {
            name.setValue(fresh.here().name());
        }
        savedName = fresh.here().name();
        sort();
    }

    /** Those one can travel to first, near before far, other dimensions after this one. */
    private void sort() {
        String sought = search.getValue().strip().toLowerCase(Locale.ROOT);
        List<Entry> all = new ArrayList<>(list.others());
        all.removeIf(entry ->
                !(title(entry).getString() + " " + dimension(entry).getString())
                        .toLowerCase(Locale.ROOT)
                        .contains(sought));
        all.sort(
                Comparator.comparing((Entry entry) -> entry.state() != State.READY)
                        .thenComparing(Entry::state)
                        .thenComparing(entry -> !isHere(entry))
                        .thenComparing(entry -> dimension(entry).getString())
                        .thenComparingDouble(this::distance)
                        .thenComparing(Entry::id));
        shown = all;
        if (shown.stream().noneMatch(entry -> entry.id().equals(picked))) {
            picked = null;
        }
        scroll(0);
        buttons();
    }

    private boolean isHere(Entry entry) {
        return entry.at().dimension() == list.here().at().dimension();
    }

    private double distance(Entry entry) {
        return Vec3.atCenterOf(entry.at().pos())
                .distanceTo(Vec3.atCenterOf(list.here().at().pos()));
    }

    /** Dimensions have no name in the game, so theirs is made readable. */
    private static Component dimension(Entry entry) {
        var id = entry.at().dimension().location();
        StringBuilder words = new StringBuilder();
        for (String word : id.getPath().replace('/', '_').split("_")) {
            if (!word.isEmpty()) {
                words.append(words.isEmpty() ? "" : " ")
                        .append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1));
            }
        }
        return Component.translatableWithFallback(id.toLanguageKey("dimension"), words.toString());
    }

    private void scroll(int by) {
        scroll = Math.clamp(scroll + by, 0, Math.max(0, shown.size() - ROWS));
    }

    private @Nullable Entry picked() {
        return shown.stream().filter(entry -> entry.id().equals(picked)).findFirst().orElse(null);
    }

    private void pick(Entry entry) {
        picked = entry.id();
        warns = false;
        says = Component.empty();
        buttons();
    }

    private void buttons() {
        lock.setMessage(
                Component.translatable(list.open() ? "slop_vigils.public" : "slop_vigils.private"));
        lock.setTooltip(Tooltip.create(line(list.open() ? "to_private" : "to_public")));
        guests.setMessage(line("guests", Math.max(0, list.guests())));
        // Also without any: embers may be about that nobody has used yet.
        guests.active = hasGuests() && (list.guests() > 0 || !list.open());
        Entry entry = picked();
        travel.active = entry != null && entry.state() == State.READY && rest <= 0;
        travel.setMessage(rest > 0 ? line("rest", clock(rest)) : line("travel"));
    }

    private static String clock(int ticks) {
        int seconds = (ticks + 19) / 20;
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    // What the player does

    private void go() {
        if (travel.active && picked != null) {
            saveName();
            ClientPlayNetworking.send(new Messages.Travel(list.here().id(), picked));
        }
    }

    private void change(boolean open) {
        savedName = name.getValue();
        ClientPlayNetworking.send(new Messages.Change(list.here().id(), savedName, open));
    }

    private void saveName() {
        if (list.here().mine() && !name.getValue().strip().equals(savedName)) {
            change(list.open());
        }
    }

    @Override
    public void removed() {
        saveName();
    }

    @Override
    public void tick() {
        if (rest > 0) {
            rest--;
            buttons();
        }
        Vec3 fire = Vec3.atCenterOf(list.here().at().pos());
        // Pushed away, or the fire is gone: the server wouldn't listen any more.
        if (minecraft.player == null || minecraft.player.position().distanceTo(fire) > 8) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        if (enter && name.isFocused()) {
            saveName();
            setFocused(null);
            return true;
        }
        if (enter && !(getFocused() instanceof Button)) {
            go();
            return true;
        }
        if ((key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) && !shown.isEmpty()) {
            step(key == GLFW.GLFW_KEY_DOWN ? 1 : -1);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private void step(int by) {
        Entry now = picked();
        int next = now == null ? 0 : Math.clamp(shown.indexOf(now) + by, 0, shown.size() - 1);
        pick(shown.get(next));
        scroll = Math.clamp(scroll, next - ROWS + 1, next);
        scroll(0);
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
        saveName();
        setFocused(null);
        if (button != 0 || !isOver(x, y)) {
            return false;
        }
        if (shown.size() > ROWS && x >= left() + EDGE + LIST_WIDTH - BAR - 2) {
            drags = true;
            drag(y);
            return true;
        }
        Entry entry = at(y);
        if (entry == null) {
            return false;
        }
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        if (canStrike(entry) && isOverStrike(x)) {
            ClientPlayNetworking.send(new Messages.Forget(list.here().id(), entry.id()));
        } else if (entry.id().equals(picked)) {
            go();
        } else {
            pick(entry);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        drags = false;
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (drags) {
            drag(y);
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    private void drag(double y) {
        double way = (y - top() - LIST_Y) / (ROWS * ROW);
        scroll = (int) Math.round(way * shown.size() - ROWS / 2.0);
        scroll(0);
    }

    private boolean isOver(double x, double y) {
        return x >= left() + EDGE
                && x < left() + EDGE + LIST_WIDTH
                && y >= top() + LIST_Y
                && y < top() + LIST_Y + ROWS * ROW;
    }

    private @Nullable Entry at(double y) {
        int row = (int) (y - top() - LIST_Y) / ROW + scroll;
        return row < shown.size() ? shown.get(row) : null;
    }

    /** A fire that is of no use any more can be struck from the list. */
    private static boolean canStrike(Entry entry) {
        return !entry.mine() && (entry.state() == State.GONE || entry.state() == State.PRIVATE);
    }

    private int strikeX() {
        return left() + EDGE + LIST_WIDTH - BAR - 4 - STRIKE;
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
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, 0xFF0C0A0A);
        for (int i = 0; i < WIDTH - 2; i += 6) {
            stone(graphics, x + 1 + i, y + 1, Math.min(6, WIDTH - 2 - i), 3, i);
            stone(graphics, x + 1 + i, y + HEIGHT - 4, Math.min(6, WIDTH - 2 - i), 3, i + 1);
        }
        for (int i = 0; i < HEIGHT - 8; i += 6) {
            stone(graphics, x + 1, y + 4 + i, 3, Math.min(6, HEIGHT - 8 - i), i + 2);
            stone(graphics, x + WIDTH - 4, y + 4 + i, 3, Math.min(6, HEIGHT - 8 - i), i + 3);
        }
        graphics.fill(x + 4, y + 4, x + WIDTH - 4, y + HEIGHT - 4, 0xFF0C0A0A);
        graphics.fill(x + 5, y + 5, x + WIDTH - 5, y + HEIGHT - 5, PANEL);
        graphics.fill(x + EDGE, y + LIST_Y, x + EDGE + LIST_WIDTH, y + LIST_Y + ROWS * ROW, HOLE);
        graphics.fill(x + EDGE, y + SAYS_Y, x + EDGE + LIST_WIDTH, y + SAYS_Y + 15, HOLE);
    }

    private static void stone(GuiGraphics graphics, int x, int y, int wide, int high, int seed) {
        int color = Noise.pick(FRAME, Noise.at(seed, 4, 2));
        graphics.fill(x, y, x + wide, y + high, 0xFF000000 | color);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        int x = left() + EDGE;
        int y = top();
        if (!list.here().mine()) {
            graphics.drawString(font, cut(title(list.here()), LIST_WIDTH), x, y + 12, TEXT);
        }
        Component count = line("count", list.others().size());
        int countX = x + LIST_WIDTH - (hasGuests() ? 74 : 0) - font.width(count);
        graphics.drawString(font, count, countX, y + 31, DIM, false);
        if (shown.isEmpty()) {
            var words =
                    font.split(line(list.others().isEmpty() ? "none" : "nothing"), LIST_WIDTH - 40);
            for (int i = 0; i < words.size(); i++) {
                graphics.drawCenteredString(
                        font, words.get(i), x + LIST_WIDTH / 2, y + LIST_Y + 50 + i * 11, DIM);
            }
        }
        boolean over = isOver(mouseX, mouseY);
        Entry pointed = over ? at(mouseY) : null;
        for (int i = 0; i < ROWS && scroll + i < shown.size(); i++) {
            Entry entry = shown.get(scroll + i);
            row(graphics, entry, x, y + LIST_Y + i * ROW, entry == pointed, mouseX);
        }
        bar(graphics, x + LIST_WIDTH - BAR, y + LIST_Y);
        Component said = says.getString().isEmpty() ? saysNow() : says;
        graphics.drawString(
                font, cut(said, LIST_WIDTH - 8), x + 4, y + SAYS_Y + 4, warns ? WARNING : TEXT);
        graphics.drawString(font, line("alone"), x, y + HEIGHT - EDGE - 11, DIM, false);
        if (pointed != null) {
            graphics.renderComponentTooltip(
                    font,
                    canStrike(pointed) && isOverStrike(mouseX)
                            ? List.of(line("forget"))
                            : about(pointed),
                    mouseX,
                    mouseY);
        } else if (font.width(said) > LIST_WIDTH - 8
                && mouseY >= y + SAYS_Y
                && mouseY < y + SAYS_Y + 15
                && mouseX >= x
                && mouseX < x + LIST_WIDTH) {
            graphics.renderTooltip(font, font.split(said, 200), mouseX, mouseY);
        }
    }

    private Component saysNow() {
        Entry entry = picked();
        return shown.isEmpty()
                ? line("ember")
                : entry == null ? line("choose") : Component.empty().append(title(entry));
    }

    private Component cut(Component text, int wide) {
        if (font.width(text) <= wide) {
            return text;
        }
        return Component.literal(
                font.plainSubstrByWidth(text.getString(), wide - font.width("...")) + "...");
    }

    private void row(GuiGraphics graphics, Entry entry, int x, int y, boolean pointed, int mouseX) {
        int wide = LIST_WIDTH - (shown.size() > ROWS ? BAR + 2 : 0);
        if (entry.id().equals(picked)) {
            graphics.fill(x, y, x + wide, y + ROW, 0xFF4A2A18);
            graphics.fill(x, y, x + 1, y + ROW, 0xFFE8772A);
        } else if (pointed) {
            graphics.fill(x, y, x + wide, y + ROW, 0xFF262120);
        }
        if (entry.state() == State.READY) {
            FlameIcon.draw(graphics, x + 5, y + 2, entry.id().hashCode());
        } else {
            FlameIcon.ash(graphics, x + 5, y + ROW - 5);
        }
        boolean strikes = canStrike(entry);
        Component detail =
                switch (entry.state()) {
                    case READY ->
                            isHere(entry)
                                    ? line("away", Math.round(distance(entry)))
                                    : dimension(entry);
                    case OUT -> line("out");
                    case PRIVATE -> Component.translatable("slop_vigils.private");
                    case GONE -> line("gone");
                };
        int right = x + LIST_WIDTH - BAR - 4 - (strikes ? STRIKE : 0);
        int detailX = right - font.width(detail);
        graphics.drawString(font, detail, detailX, y + 5, DIM, false);
        int color = entry.state() == State.READY ? TEXT : GONE;
        graphics.drawString(font, cut(title(entry), detailX - x - 24), x + 18, y + 5, color, false);
        if (strikes) {
            boolean on = pointed && isOverStrike(mouseX);
            graphics.drawString(font, "x", strikeX() + 4, y + 4, on ? WARNING : DIM, false);
        }
    }

    private List<Component> about(Entry entry) {
        List<Component> lines = new ArrayList<>();
        lines.add(title(entry));
        var pos = entry.at().pos();
        lines.add(
                Component.empty()
                        .append(dimension(entry))
                        .append(" " + pos.getX() + " " + pos.getY() + " " + pos.getZ())
                        .withStyle(ChatFormatting.GRAY));
        if (entry.mine()) {
            lines.add(line("yours").copy().withStyle(ChatFormatting.GOLD));
        } else if (!entry.ownerName().isEmpty() && !entry.name().isEmpty()) {
            lines.add(
                    Component.translatable("slop_vigils.fire.of", entry.ownerName())
                            .withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private void bar(GuiGraphics graphics, int x, int y) {
        if (shown.size() <= ROWS) {
            return;
        }
        int all = ROWS * ROW;
        int high = Math.max(10, all * ROWS / shown.size());
        int down = (all - high) * scroll / (shown.size() - ROWS);
        graphics.fill(x, y, x + BAR, y + all, 0xFF1E1A19);
        graphics.fill(x, y + down, x + BAR, y + down + high, 0xFF726D64);
    }
}
