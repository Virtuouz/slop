package io.github.virtuouz.slop.titles.client.draw;

import io.github.virtuouz.slop.titles.api.BarInfo;
import io.github.virtuouz.slop.titles.client.Cards;
import io.github.virtuouz.slop.titles.client.Library;
import io.github.virtuouz.slop.titles.client.api.ClientTitles;
import io.github.virtuouz.slop.titles.client.mixin.BossHealthOverlayAccessor;
import io.github.virtuouz.slop.titles.impl.Kinds;
import io.github.virtuouz.slop.titles.impl.Stack;
import io.github.virtuouz.slop.titles.impl.Trail;
import io.github.virtuouz.slop.titles.impl.data.BarFile;
import io.github.virtuouz.slop.titles.impl.data.BarLook;
import io.github.virtuouz.slop.titles.impl.data.Names;
import io.github.virtuouz.slop.titles.impl.data.Picture;
import io.github.virtuouz.slop.titles.impl.data.TitleStyle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.BossEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The boss bars that a file knows, drawn in their style. The game's own way of drawing goes on for
 * all others, a little lower if a styled one is above them.
 */
public final class Bars {
    private static final int FIRST = 3;
    // The game's own bar with its name.
    private static final int OWN_STEP = 19;
    private static final int OWN_BAR = 9;
    // How long a new look takes to appear.
    private static final int CHANGE_TICKS = 10;

    /** What is known about one bar. */
    private static final class State {
        private final Trail trail = new Trail();
        // What the look was chosen by.
        @Nullable private Component name;
        @Nullable private BarInfo info;
        private int version = -1;

        @Nullable private ResourceLocation file;
        @Nullable private BarFile bar;
        @Nullable private BarLook look;
        private boolean announced;
        private double changedAt;
        private float health = -1;

        // The name as drawn, and what it was made for.
        @Nullable private NameText text;
        @Nullable private Component textOf;
        private int textVersion = -1;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, BarInfo> TOLD = new HashMap<>();
    private static final List<Function<UUID, ClientTitles.SecondBar>> SECOND = new ArrayList<>();
    private static final Map<UUID, Stack.Place> PLACES = new LinkedHashMap<>();
    private static final Set<UUID> STYLED = new HashSet<>();
    private static int end;

    private Bars() {}

    public static void secondBars(Function<UUID, ClientTitles.SecondBar> source) {
        SECOND.add(source);
    }

    public static void told(UUID bar, BarInfo info) {
        TOLD.put(bar, info);
    }

    public static void reset() {
        STATES.clear();
        TOLD.clear();
        STYLED.clear();
        end = 0;
    }

    public static boolean anyStyled() {
        return STATES.values().stream().anyMatch(state -> state.look != null);
    }

    public static boolean isStyled(UUID bar) {
        return STYLED.contains(bar);
    }

    public static int end() {
        return end;
    }

    /** Once a tick: bars that are new, or belong to someone else now, get their card. */
    public static void tick() {
        Map<UUID, ? extends BossEvent> events = events();
        STATES.keySet().retainAll(events.keySet());
        if (events.isEmpty()) {
            STYLED.clear();
            end = 0;
        }
        events.values()
                .forEach(event -> {
                    State state = state(event);
                    if (!state.announced) {
                        state.announced = true;
                        if (state.file != null) {
                            Cards.moment(Kinds.BOSS_BAR, state.file, event.getName(), tag -> false);
                        }
                    }
                    if (state.file != null && event.getProgress() < state.health - 0.001F) {
                        Cards.hurry(state.file);
                    }
                    if (state.file != null) {
                        Cards.stillThere(state.file);
                    }
                    state.health = event.getProgress();
                });
    }

    private static Map<UUID, ? extends BossEvent> events() {
        return ((BossHealthOverlayAccessor) Minecraft.getInstance().gui.getBossOverlay())
                .slop_titles$events();
    }

    private static double time() {
        return Cards.now() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    private static State state(BossEvent event) {
        State state = STATES.computeIfAbsent(event.getId(), id -> new State());
        BarInfo info = TOLD.get(event.getId());
        if (state.version == Library.version()
                && state.info == info
                && event.getName().equals(state.name)) {
            return state;
        }
        state.version = Library.version();
        state.info = info;
        state.name = event.getName();
        Optional<Map.Entry<ResourceLocation, BarFile>> found =
                Optional.ofNullable(info)
                        .flatMap(BarInfo::bar)
                        .filter(Library.bars()::containsKey)
                        .map(id -> Map.entry(id, Library.bars().get(id)))
                        .or(() -> {
                            Set<ResourceLocation> entities = new HashSet<>();
                            Set<String> keys = new HashSet<>();
                            read(event.getName(), entities, keys);
                            return BarFile.select(Library.bars(), entities, keys);
                        });
        ResourceLocation file = found.map(Map.Entry::getKey).orElse(null);
        if (!java.util.Objects.equals(file, state.file)) {
            // Another life or form, with a card of its own.
            state.announced = false;
            state.changedAt = time();
            state.file = file;
        }
        state.bar = found.map(Map.Entry::getValue).orElse(null);
        state.look =
                state.bar == null
                        ? null
                        : Library.style(state.bar.style()).flatMap(TitleStyle::bar).orElse(null);
        return state;
    }

    /** Whose name this is: the game's own names carry their entity, even if it was renamed. */
    static void read(
            Component name, Collection<ResourceLocation> entities, Collection<String> keys) {
        if (name.getContents() instanceof TranslatableContents text) {
            keys.add(text.getKey());
            for (Object part : text.getArgs()) {
                if (part instanceof Component inner) {
                    read(inner, entities, keys);
                }
            }
        }
        HoverEvent hover = name.getStyle().getHoverEvent();
        if (hover != null) {
            HoverEvent.EntityTooltipInfo entity = hover.getValue(HoverEvent.Action.SHOW_ENTITY);
            if (entity != null) {
                entities.add(BuiltInRegistries.ENTITY_TYPE.getKey(entity.type));
            }
        }
        name.getSiblings().forEach(inner -> read(inner, entities, keys));
    }

    // Drawing. See BossHealthOverlayMixin.

    /** Before the first bar: finds a place for each. */
    public static void begin(GuiGraphics graphics, Collection<? extends BossEvent> events) {
        PLACES.clear();
        STYLED.clear();
        if (!Cards.settings().bossBars()) {
            end = events.isEmpty() ? 0 : ownEnd(events.size(), graphics.guiHeight());
            return;
        }
        List<Stack.Block> blocks = new ArrayList<>();
        List<UUID> ids = new ArrayList<>();
        double time = time();
        for (BossEvent event : events) {
            State state = state(event);
            ids.add(event.getId());
            if (state.look != null) {
                STYLED.add(event.getId());
            }
            blocks.add(
                    state.look == null
                            ? new Stack.Block(0, OWN_STEP, true)
                            : new Stack.Block(
                                    state.look.width() + 40, state.look.fullHeight(), false));
        }
        if (STYLED.isEmpty()) {
            end = events.isEmpty() ? 0 : ownEnd(events.size(), graphics.guiHeight());
            return;
        }
        int scale = scale();
        List<Stack.Place> places =
                Stack.fit(
                        blocks,
                        FIRST,
                        graphics.guiHeight() * 0.36,
                        graphics.guiWidth(),
                        scale,
                        Math.max(1, (int) Math.round(scale * Cards.settings().size())));
        double last = 0;
        for (int i = 0; i < places.size(); i++) {
            Stack.Place place = places.get(i);
            PLACES.put(ids.get(i), place);
            Stack.Block block = blocks.get(i);
            State state = STATES.get(ids.get(i));
            if (state.look == null || share(state, time) > 0.05) {
                last =
                        place.y()
                                + (block.fixed()
                                        ? block.height()
                                        : block.height() * (double) place.pixels() / scale);
            }
        }
        end = (int) Math.ceil(last);
    }

    private static int ownEnd(int bars, int height) {
        return Math.min(FIRST + bars * OWN_STEP, height / 3 + OWN_STEP);
    }

    private static int scale() {
        return Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
    }

    private static double share(State state, double time) {
        return !state.announced || state.file == null
                ? 0
                : Cards.barShare(state.file, state.changedAt, time)
                        * Math.clamp((time - state.changedAt) / CHANGE_TICKS, 0, 1);
    }

    /** How many bars the game may draw: with styled ones among them, all. */
    public static int heightFor(int height) {
        return STYLED.isEmpty() ? height : Integer.MAX_VALUE;
    }

    /** How far the game's own bar moves to make room. */
    public static int shift(BossEvent event, int y) {
        Stack.Place place = PLACES.get(event.getId());
        return place == null ? 0 : (int) Math.round(place.y()) + OWN_BAR - y;
    }

    public static void draw(GuiGraphics graphics, BossEvent event) {
        State state = STATES.get(event.getId());
        Stack.Place place = PLACES.get(event.getId());
        if (state == null || state.look == null || place == null) {
            return;
        }
        double time = time();
        double health = Math.clamp(event.getProgress(), 0, 1);
        double trail = state.trail.update(health, time);
        Painter painter = new Painter(graphics);
        painter.alpha = (float) share(state, time);
        if (painter.alpha <= 0.01F) {
            return;
        }
        BarLook look = state.look;
        int scale = scale();
        float unit = place.pixels() / (float) scale;
        double middle = graphics.guiWidth() * scale / 2.0;
        graphics.pose().pushPose();
        // The corner of its fill, on a whole pixel of the screen.
        graphics.pose()
                .translate(
                        (float) (Math.floor(middle - look.width() * place.pixels() / 2.0) / scale),
                        (float)
                                (Math.round(place.y() * scale + look.top() * place.pixels())
                                        / (double) scale),
                        0);
        graphics.pose().scale(unit, unit, 1);

        boolean weak =
                state.info != null && state.info.weak().isPresent()
                        ? state.info.weak().get()
                        : state.bar.weakColor().filter(event.getColor()::equals).isPresent();
        boolean still = Cards.settings().lessMotion();
        // Chains and tall ornaments end at the bar above.
        int ceiling = place.y() > FIRST ? -look.top() - 2 : -look.top() - 200;
        List<Integer> shifts = weak ? look.weak().shift() : List.of();
        ClientTitles.SecondBar second = second(event.getId());
        for (int i = 0; i < Math.max(1, shifts.size()); i++) {
            int down = shifts.isEmpty() ? 0 : shifts.get(i);
            int every = look.weak().every();
            painter.clip(
                    i == 0 ? -10_000 : i * every,
                    ceiling,
                    i >= shifts.size() - 1 ? 10_000 : (i + 1) * every);
            body(painter, look, state, event, second, health, trail, weak, down, time, still);
        }
        painter.noClip();

        List<Integer> ink = weak ? look.weak().ink().orElse(look.name().colors()) : null;
        name(state, look, event.getName())
                .draw(
                        painter,
                        look.width() / 2,
                        look.nameY(),
                        ink == null ? look.name().colors() : ink,
                        look.name().rim());
        painter.flush();
        graphics.pose().popPose();
    }

    private static void body(
            Painter painter,
            BarLook look,
            State state,
            BossEvent event,
            @Nullable ClientTitles.SecondBar second,
            double health,
            double trail,
            boolean weak,
            int y,
            double time,
            boolean still) {
        int width = look.width();
        int left = health > 0 ? Math.max(1, (int) Math.round(width * health)) : 0;
        int pale = Math.max(left, (int) Math.round(width * trail));
        (weak ? look.weak().back().or(look::back) : look.back())
                .ifPresent(back -> picture(painter, back, y, time, still));
        look.second()
                .filter(room -> second != null)
                .ifPresent(room -> second(painter, room, second, y, time, still));
        fill(painter, look, 0, left, weak ? 3 : 0, y);
        fill(painter, look, left, pale, 1, y);
        fill(painter, look, pale, width, 2, y);
        if (left > 0 && left < width && look.edge().isPresent()) {
            int wide = look.height() < 8 ? 1 : 2;
            int color = look.edge().get();
            painter.box(left - wide, y, wide, look.height(), color, color);
        }
        look.glow()
                .filter(glow -> !weak)
                .ifPresent(glow -> glow(painter, glow, left, y, time, still));
        (weak ? look.weak().front().or(look::front) : look.front())
                .ifPresent(front -> picture(painter, front, y, time, still));
        look.notch()
                .ifPresent(notch -> {
                    for (float at : notches(state, event)) {
                        painter.part(
                                notch.texture(),
                                Math.round(width * at) - notch.width() / 2,
                                y + notch.y(),
                                notch.width(),
                                notch.height(),
                                0,
                                at < health ? 0 : notch.height(),
                                notch.width(),
                                notch.height() * 2,
                                Painter.WHITE,
                                false);
                    }
                });
    }

    private static void picture(
            Painter painter, Picture picture, int y, double time, boolean still) {
        painter.picture(picture, picture.x().orElse(0), y + picture.y(), time, still);
    }

    /** Part of a row of the fill, which repeats to the right. */
    private static void fill(Painter painter, BarLook look, int from, int to, int row, int y) {
        int tile = look.fill().width();
        for (int x = from; x < to; ) {
            int u = x % tile;
            int size = Math.min(tile - u, to - x);
            painter.part(
                    look.fill().texture(),
                    x,
                    y,
                    size,
                    look.height(),
                    u,
                    row * look.height(),
                    tile,
                    look.height() * 4,
                    Painter.WHITE,
                    false);
            x += size;
        }
    }

    private static void glow(
            Painter painter, Picture glow, int left, int y, double time, boolean still) {
        int x = glow.x().orElse(0);
        painter.part(
                glow.texture(),
                x,
                y + glow.y(),
                Math.clamp(left - x, 0, glow.width()),
                glow.height(),
                0,
                glow.stage(time, still) * glow.height(),
                glow.width(),
                glow.height() * glow.stages(),
                Painter.WHITE,
                false);
    }

    private static void second(
            Painter painter,
            BarLook.Second room,
            ClientTitles.SecondBar bar,
            int y,
            double time,
            boolean still) {
        room.back().ifPresent(back -> picture(painter, back, y, time, still));
        if (bar.filled() == ClientTitles.SecondBar.LOCKED) {
            for (int x = 1; x + 2 <= room.width(); x += 6) {
                painter.box(room.x() + x, y + room.y(), 2, room.height(), 0xFFA89D92, 0xFF796F67);
            }
            return;
        }
        int filled = Math.round(room.width() * Math.clamp(bar.filled(), 0F, 1F));
        if (bar.filled() > 0 && !bar.full()) {
            filled = Math.min(room.width(), Math.max(5, filled));
        }
        List<Integer> ink = bar.full() ? room.full() : room.ink();
        int upper = (room.height() + 1) / 2;
        painter.box(room.x(), y + room.y(), filled, upper, ink.get(0), ink.get(0));
        painter.box(
                room.x(),
                y + room.y() + upper,
                filled,
                room.height() - upper,
                ink.get(1),
                ink.get(1));
    }

    @Nullable
    private static ClientTitles.SecondBar second(UUID id) {
        for (Function<UUID, ClientTitles.SecondBar> source : SECOND) {
            ClientTitles.SecondBar bar = source.apply(id);
            if (bar != null) {
                return bar;
            }
        }
        return null;
    }

    /** From the server, else from the file, else those that the bar itself has. */
    private static List<Float> notches(State state, BossEvent event) {
        if (state.info != null && !state.info.notches().isEmpty()) {
            return state.info.notches();
        }
        if (!state.bar.notches().isEmpty()) {
            return state.bar.notches();
        }
        int parts =
                switch (event.getOverlay()) {
                    case PROGRESS -> 1;
                    case NOTCHED_6 -> 6;
                    case NOTCHED_10 -> 10;
                    case NOTCHED_12 -> 12;
                    case NOTCHED_20 -> 20;
                };
        List<Float> notches = new ArrayList<>();
        for (int i = 1; i < parts; i++) {
            notches.add(i / (float) parts);
        }
        return notches;
    }

    /** The whole name if there is room for it, else without its epithet, else smaller. */
    private static NameText name(State state, BarLook look, Component name) {
        if (state.text == null
                || state.textVersion != Library.version()
                || !name.equals(state.textOf)) {
            state.textVersion = Library.version();
            state.textOf = name;
            NameText whole = NameText.fit(name, look.name(), 10_000, 0);
            String[] parts = Names.split(name.getString());
            state.text =
                    whole.width <= look.maxName()
                            ? whole
                            : NameText.fit(
                                    parts.length > 1 ? Component.literal(parts[0]) : name,
                                    look.name(),
                                    look.maxName(),
                                    0);
        }
        return state.text;
    }
}
