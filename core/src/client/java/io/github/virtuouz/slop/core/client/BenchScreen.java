package io.github.virtuouz.slop.core.client;

import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchRow;
import io.github.virtuouz.slop.core.api.gear.bench.BenchTab;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.core.impl.gear.ReworkPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2i;
import org.joml.Vector2ic;

/**
 * Any mod's bench: pick a tab, then a row, then press the button. It only shows and asks; the
 * server decides.
 */
public final class BenchScreen extends AbstractContainerScreen<BenchMenu> {
    private static final int ROWS = 4;
    private static final int TEXT = 0xE0D8C8;
    private static final int WARNING = 0xFF6A5A;
    // The list, and above it the tabs next to each other.
    private static final int LIST_X = 42;
    private static final int LIST_WIDTH = 127;
    // The box that says what will happen, with the result at its end.
    private static final int SAYS_Y = 93;
    private static final int SAYS_HEIGHT = 22;
    private static final int RESULT_X = 150;
    private static final int RESULT_Y = 96;
    // What tooltips keep free around them.
    private static final int EDGE = 4;

    private final ResourceLocation background;
    private final List<Button> tabButtons = new ArrayList<>();
    private final List<Button> rowButtons = new ArrayList<>();
    private Button action;

    // What the mods answered, and what lay in the slots then.
    private BenchView view;
    private List<Map.Entry<ResourceLocation, BenchTab>> tabs = List.of();
    private List<BenchRow> rows = List.of();
    private Optional<BenchOffer> offer = Optional.empty();
    private Component says = Component.empty();
    private boolean warns;

    private ResourceLocation tab;
    private String picked;
    private int scroll;

    private BenchScreen(
            BenchMenu menu, Inventory inventory, Component title, ResourceLocation background) {
        super(menu, inventory, title);
        this.background = background;
        imageWidth = 176;
        imageHeight = 214;
        inventoryLabelY = 121;
    }

    /**
     * Call once for each bench, while the player's game starts.
     *
     * @param background 176 by 214 in the corner of a 256 square, with everything in the places of
     *     Slop Weapons' {@code weapon_workbench.png}
     */
    public static void register(MenuType<BenchMenu> menu, ResourceLocation background) {
        MenuScreens.<BenchMenu, BenchScreen>register(
                menu,
                (opened, inventory, title) ->
                        new BenchScreen(opened, inventory, title, background));
    }

    @Override
    protected void init() {
        super.init();
        tabButtons.clear();
        rowButtons.clear();
        for (int i = 0; i < ROWS; i++) {
            int row = i;
            rowButtons.add(
                    addRenderableWidget(
                            Button.builder(Component.empty(), button -> pick(scroll + row))
                                    .bounds(leftPos + LIST_X, topPos + 34 + 14 * i, LIST_WIDTH, 14)
                                    .build()));
        }
        action =
                addRenderableWidget(
                        Button.builder(Component.empty(), button -> press())
                                .bounds(leftPos + 7, topPos + 78, 32, 14)
                                .build());
        layTabs();
        ask();
    }

    private void layTabs() {
        tabButtons.forEach(this::removeWidget);
        tabButtons.clear();
        int step = tabs.isEmpty() ? 0 : (LIST_WIDTH + 2) / tabs.size();
        for (int i = 0; i < tabs.size(); i++) {
            ResourceLocation id = tabs.get(i).getKey();
            tabButtons.add(
                    addRenderableWidget(
                            Button.builder(tabs.get(i).getValue().name(), button -> show(id))
                                    .bounds(leftPos + LIST_X + step * i, topPos + 18, step - 2, 14)
                                    .build()));
        }
    }

    private void show(ResourceLocation id) {
        tab = id;
        picked = null;
        scroll = 0;
        ask();
    }

    private void pick(int row) {
        if (row < rows.size()) {
            picked = rows.get(row).id();
            ask();
        }
    }

    private void press() {
        if (picked != null && offer.orElse(null) instanceof BenchOffer.Change change) {
            ClientPlayNetworking.send(
                    new ReworkPayload(menu.containerId, tab, picked, change.breaks()));
            // One press is one change, however fast the next one comes.
            picked = null;
            ask();
        }
    }

    @Override
    protected void containerTick() {
        // The mods are only asked again once something else lies there.
        if (!same(menu.getSlot(BenchMenu.ITEM).getItem(), view.item())
                || !same(menu.getSlot(BenchMenu.MATERIAL).getItem(), view.material())
                || !same(menu.getSlot(BenchMenu.PART).getItem(), view.part())) {
            ask();
        }
    }

    private static boolean same(ItemStack now, ItemStack then) {
        return ItemStack.matches(now, then);
    }

    /** The shown tab, if there is one. */
    private Optional<BenchTab> tab() {
        return tabs.stream()
                .filter(entry -> entry.getKey().equals(tab))
                .map(Map.Entry::getValue)
                .findFirst();
    }

    /** Asks the mods about what lies in the slots, and shows what they say. */
    private void ask() {
        view = menu.view();
        List<ResourceLocation> before = tabs.stream().map(Map.Entry::getKey).toList();
        tabs = BenchMenu.tabs(view);
        if (!before.equals(tabs.stream().map(Map.Entry::getKey).toList())) {
            layTabs();
        }
        if (tab().isEmpty() && !tabs.isEmpty()) {
            tab = tabs.getFirst().getKey();
            picked = null;
            scroll = 0;
        }
        rows = tab().map(shown -> shown.rows(view)).orElse(List.of());
        scroll = Math.max(0, Math.min(scroll, rows.size() - ROWS));
        // The item changed, or the swap is done.
        if (rows.stream().noneMatch(row -> row.id().equals(picked) && !row.fitted())) {
            picked = null;
        }
        offer = picked == null ? Optional.empty() : tab().map(shown -> shown.offer(view, picked));
        say();
        showButtons();
    }

    private void say() {
        warns = false;
        if (tab().isEmpty()) {
            says = line("insert", gear());
        } else if (offer.isEmpty()) {
            says = tab().get().prompt(view);
            warns = rows.isEmpty();
        } else {
            switch (offer.get()) {
                case BenchOffer.Refused refused -> {
                    says = refused.why();
                    warns = true;
                }
                case BenchOffer.Change change -> {
                    says = change.says();
                    warns = change.warning().isPresent();
                }
            }
        }
    }

    /** Everything that can be worked on here, such as "a weapon or a piece of armor". */
    private static Component gear() {
        List<Component> kinds =
                BenchTabs.all().values().stream().map(BenchTab::gear).distinct().toList();
        MutableComponent all = Component.empty();
        for (int i = 0; i < kinds.size(); i++) {
            all.append(i == 0 ? Component.empty() : line("or")).append(kinds.get(i));
        }
        return all;
    }

    private void showButtons() {
        for (int i = 0; i < tabButtons.size(); i++) {
            Component name = tabs.get(i).getValue().name();
            tabButtons.get(i).setMessage(tabs.get(i).getKey().equals(tab) ? lit(name) : name);
        }
        for (int i = 0; i < ROWS; i++) {
            Button button = rowButtons.get(i);
            button.visible = scroll + i < rows.size();
            if (button.visible) {
                showRow(button, rows.get(scroll + i));
            }
        }
        action.setMessage(
                tab().map(shown -> shown.action(view, Optional.ofNullable(picked)))
                        .orElse(Component.empty()));
        action.visible = tab().isPresent();
        action.active = offer.orElse(null) instanceof BenchOffer.Change;
        action.setTooltip(
                offer.orElse(null) instanceof BenchOffer.Change
                        ? Tooltip.create(everything())
                        : null);
    }

    /** All that is said, also what doesn't fit into the box. */
    private Component everything() {
        if (!(offer.orElse(null) instanceof BenchOffer.Change change)
                || change.warning().isEmpty()
                || says.getString().contains(change.warning().get().getString())) {
            return says;
        }
        return says.copy().append("\n").append(change.warning().get());
    }

    /** No tooltip of a row or button may lie on the box that says what will be lost. */
    @Override
    public void setTooltipForNextRenderPass(
            List<FormattedCharSequence> lines, ClientTooltipPositioner where, boolean instead) {
        super.setTooltipForNextRenderPass(lines, this::beside, instead);
    }

    /** Right of the bench if there is room, else left of it, else above the box. */
    private Vector2ic beside(
            int screenWidth, int screenHeight, int mouseX, int mouseY, int across, int down) {
        int y = Math.max(EDGE, Math.min(mouseY - 12, screenHeight - down - EDGE));
        int right = leftPos + imageWidth + 2 * EDGE;
        if (right + across + EDGE <= screenWidth) {
            return new Vector2i(right, y);
        }
        int left = leftPos - 2 * EDGE - across;
        if (left >= EDGE) {
            return new Vector2i(left, y);
        }
        int over = mouseY - 2 * EDGE - down;
        return new Vector2i(
                Math.max(EDGE, Math.min(mouseX + 12, screenWidth - across - EDGE)),
                Math.max(EDGE, over >= EDGE ? over : topPos + SAYS_Y - EDGE - down));
    }

    private void showRow(Button button, BenchRow row) {
        button.active = row.refusal().isEmpty();
        button.setMessage(
                row.fitted()
                        ? line("fitted", row.name())
                        : row.id().equals(picked) ? line("selected", row.name()) : row.name());
        MutableComponent about = row.about().copy();
        boolean described = !about.getString().isEmpty();
        row.refusal().ifPresent(why -> about.append(described ? "\n" : "").append(why));
        button.setTooltip(described || row.refusal().isPresent() ? Tooltip.create(about) : null);
    }

    private static Component lit(Component name) {
        return name.copy().withStyle(ChatFormatting.UNDERLINE, ChatFormatting.GOLD);
    }

    private static Component line(String key, Object... values) {
        return Component.translatable("workbench.slop_weapons." + key, values);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (rows.size() > ROWS && vertical != 0) {
            scroll -= (int) Math.signum(vertical);
            scroll = Math.max(0, Math.min(scroll, rows.size() - ROWS));
            showButtons();
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        renderTooltip(graphics, mouseX, mouseY);
        if (result().isPresent() && isHovering(RESULT_X, RESULT_Y, 16, 16, mouseX, mouseY)) {
            graphics.renderTooltip(font, result().get(), mouseX, mouseY);
        } else if (isHovering(7, SAYS_Y, imageWidth - 14, SAYS_HEIGHT, mouseX, mouseY)
                && (lines().size() > 2 || result().isPresent())) {
            graphics.renderTooltip(font, font.split(everything(), 200), mouseX, mouseY);
        }
    }

    /** What the item would be after the change. */
    private Optional<ItemStack> result() {
        return offer.orElse(null) instanceof BenchOffer.Change change
                ? Optional.of(change.result())
                : Optional.empty();
    }

    private List<FormattedCharSequence> lines() {
        return font.split(says, (result().isPresent() ? RESULT_X - 2 : imageWidth - 10) - 10);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float delta, int mouseX, int mouseY) {
        graphics.blit(background, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        graphics.drawString(
                font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        List<FormattedCharSequence> lines = lines();
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            graphics.drawString(
                    font, lines.get(i), 10, SAYS_Y + 2 + 10 * i, warns ? WARNING : TEXT, false);
        }
        result().ifPresent(stack -> {
            graphics.renderItem(stack, RESULT_X, RESULT_Y);
            graphics.renderItemDecorations(font, stack, RESULT_X, RESULT_Y);
        });
    }
}
