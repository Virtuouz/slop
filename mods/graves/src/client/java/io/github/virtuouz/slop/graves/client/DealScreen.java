package io.github.virtuouz.slop.graves.client;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.impl.DealMessages.Buy;
import io.github.virtuouz.slop.graves.impl.DealMessages.Deal;
import io.github.virtuouz.slop.graves.impl.DealMessages.Done;
import io.github.virtuouz.slop.graves.impl.DealMessages.Goods;
import io.github.virtuouz.slop.graves.impl.DealMessages.Look;
import io.github.virtuouz.slop.graves.impl.DealMessages.Offer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Buying graves back from Sorrow, on the cloth from its back. It only shows and asks; the server
 * decides. The picture is made by {@code art/scripts/stall.mjs}.
 */
final class DealScreen extends Screen {
    private static final ResourceLocation PICTURE = SlopGraves.id("textures/gui/sorrow.png");
    private static final int PICTURE_WIDTH = 512;
    private static final int PICTURE_HEIGHT = 256;
    private static final int WIDTH = 304;
    private static final int HEIGHT = 220;
    private static final int TOP = 14;
    // Where the torn end of the cloth begins, which moves.
    private static final int HEM = 196;
    private static final int STRIP = 4;

    // Beside the panel in the picture.
    private static final int PARTS = 308;
    private static final int BUTTON_V = 66;
    private static final int SLIDER_V = 126;
    private static final int MASK_V = 146;
    private static final int MASK_WIDTH = 26;
    private static final int MASK_HEIGHT = 34;

    private static final int LIST_X = 11;
    private static final int LIST_Y = 46;
    private static final int ROW_WIDTH = 114;
    private static final int ROW = 22;
    private static final int ROWS = 6;
    private static final int GOODS_X = 133;
    private static final int GOODS_Y = 67;
    private static final int GOODS_WIDTH = 162;
    private static final int SLOT = 18;
    private static final int COLUMNS = 9;
    private static final int LINES = 5;

    // With less room than this beside it, it lies in the middle, over Sorrow.
    private static final int ASIDE = 110;
    private static final int TEXT = 0xE0D8C8;
    private static final int DIM = 0x9C9284;
    private static final int GOLD = 0xD9B45A;
    private static final int WARNING = 0xFF7A66;

    private Deal deal;
    private final Map<UUID, Goods> goods = new HashMap<>();
    private int picked;
    private int scroll;
    private int goodsScroll;
    // The stack that the arrow keys are at, or -1.
    private int stack = -1;
    private boolean waits;
    private @Nullable Buying buying;

    private DealScreen(Deal deal) {
        super(Component.translatable("entity.slop_graves.sorrow"));
        this.deal = deal;
        ask();
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                Deal.TYPE, (deal, context) -> told(context.client(), deal));
        ClientPlayNetworking.registerGlobalReceiver(
                Goods.TYPE,
                (goods, context) -> {
                    if (context.client().screen instanceof DealScreen open) {
                        open.goods.put(goods.grave(), goods);
                    }
                });
    }

    private static void told(Minecraft game, Deal deal) {
        DealScreen open = game.screen instanceof DealScreen screen ? screen : null;
        if (deal.sorrow() == Deal.NOBODY || deal.offers().isEmpty()) {
            if (open != null) {
                open.onClose();
            }
            if (game.player != null && !deal.says().getString().isEmpty()) {
                game.player.displayClientMessage(deal.says(), true);
            }
        } else if (open != null) {
            open.show(deal);
        } else if (game.screen == null) {
            game.setScreen(new DealScreen(deal));
        } else {
            // Something else came up meanwhile, such as the menu.
            ClientPlayNetworking.send(new Done());
        }
    }

    private void show(Deal fresh) {
        UUID before = offer().grave();
        deal = fresh;
        waits = false;
        // What is left in it may be less now.
        goods.clear();
        int same = -1;
        for (int i = 0; i < deal.offers().size(); i++) {
            if (deal.offers().get(i).grave().equals(before)) {
                same = i;
            }
        }
        pick(same < 0 ? picked : same);
        rebuildWidgets();
    }

    private Offer offer() {
        return deal.offers().get(picked);
    }

    private void ask() {
        if (!goods.containsKey(offer().grave())) {
            ClientPlayNetworking.send(new Look(offer().grave()));
        }
    }

    private void pick(int index) {
        picked = Mth.clamp(index, 0, deal.offers().size() - 1);
        scroll = Mth.clamp(scroll, picked - ROWS + 1, picked);
        scrollList(0);
        goodsScroll = 0;
        stack = -1;
        ask();
        name();
    }

    private void scrollList(int by) {
        scroll = Mth.clamp(scroll + by, 0, Math.max(0, deal.offers().size() - ROWS));
    }

    private void scrollGoods(int by) {
        goodsScroll = Mth.clamp(goodsScroll + by, 0, Math.max(0, lines() - LINES));
    }

    private int lines() {
        return Mth.positiveCeilDiv(stacks().size(), COLUMNS);
    }

    private List<ItemStack> stacks() {
        Goods known = goods.get(offer().grave());
        return known == null ? List.of() : known.stacks();
    }

    private int left() {
        return width >= WIDTH + ASIDE ? width - WIDTH - 10 : (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    // ---------------------------------------------------------------- what can be pressed

    @Override
    protected void init() {
        for (int i = 0; i < ROWS; i++) {
            addRenderableWidget(new Row(i));
        }
        buying = addRenderableWidget(new Buying());
        name();
    }

    @Override
    protected void setInitialFocus() {
        // Enter then buys at once, and the arrows still choose.
        setInitialFocus(buying);
    }

    private void name() {
        if (buying != null) {
            buying.setMessage(says(offer().paid() ? "fetch" : "buy"));
        }
    }

    private boolean isEnough() {
        return emeralds() >= offer().price();
    }

    /** As the server counts: neither named ones nor those in boxes. */
    private int emeralds() {
        Inventory inventory = minecraft.player.getInventory();
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack one = inventory.getItem(i);
            if (one.getComponentsPatch().isEmpty()) {
                count += one.is(Items.EMERALD) ? one.getCount() : 0;
                count += one.is(Items.EMERALD_BLOCK) ? 9 * one.getCount() : 0;
            }
        }
        return count;
    }

    private void buy() {
        if (!waits && isEnough()) {
            waits = true;
            ClientPlayNetworking.send(new Buy(offer().grave(), offer().price()));
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_UP -> pick(picked - 1);
            case GLFW.GLFW_KEY_DOWN -> pick(picked + 1);
            case GLFW.GLFW_KEY_LEFT -> step(-1);
            case GLFW.GLFW_KEY_RIGHT -> step(1);
            default -> {
                if (minecraft.options.keyInventory.matches(key, scan)) {
                    onClose();
                    return true;
                }
                return super.keyPressed(key, scan, modifiers);
            }
        }
        triggerImmediateNarration(true);
        return true;
    }

    /** From stack to stack, for whoever has no mouse. */
    private void step(int by) {
        if (!stacks().isEmpty()) {
            stack = Mth.clamp(stack + by, 0, stacks().size() - 1);
            goodsScroll = Mth.clamp(goodsScroll, stack / COLUMNS - LINES + 1, stack / COLUMNS);
        }
    }

    @Override
    public void mouseMoved(double x, double y) {
        stack = -1;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double down) {
        int by = -(int) Math.signum(down);
        if (x < left() + GOODS_X - 4) {
            scrollList(by);
        } else {
            scrollGoods(by);
        }
        return true;
    }

    @Override
    public void tick() {
        var sorrow = minecraft.level.getEntity(deal.sorrow());
        // The server wouldn't listen any more.
        if (sorrow == null
                || !minecraft.player.isAlive()
                || minecraft.player.distanceTo(sorrow) > 10) {
            onClose();
        }
    }

    @Override
    public void removed() {
        ClientPlayNetworking.send(new Done());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- how it looks

    /** The world stays sharp: Sorrow kneels beside it. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fillGradient(0, 0, width, height, 0x30080609, 0x80080609);
        int x = left();
        int y = top();
        RenderSystem.enableBlend();
        part(graphics, x, y + TOP, 0, TOP, WIDTH, HEM - TOP);
        // The torn end hangs in a wind that isn't there.
        double time = (minecraft.level.getGameTime() % 1_000_000 + partialTick) / 20.0;
        for (int at = 0; at < WIDTH; at += STRIP) {
            double sway =
                    Math.sin(at * 0.045 - time * 1.3) + 0.6 * Math.sin(at * 0.11 + time * 0.9);
            int down = (int) Math.round(sway * 1.3);
            // Stretched, so that it stays sewn to the rest.
            graphics.blit(
                    PICTURE,
                    x + at,
                    y + HEM,
                    STRIP,
                    HEIGHT - HEM + down,
                    at,
                    HEM,
                    STRIP,
                    HEIGHT - HEM,
                    PICTURE_WIDTH,
                    PICTURE_HEIGHT);
        }
        part(graphics, x + (WIDTH - MASK_WIDTH) / 2, y, PARTS, MASK_V, MASK_WIDTH, MASK_HEIGHT);
        RenderSystem.disableBlend();
    }

    private static void part(GuiGraphics graphics, int x, int y, int u, int v, int wide, int high) {
        graphics.blit(PICTURE, x, y, u, v, wide, high, PICTURE_WIDTH, PICTURE_HEIGHT);
    }

    private static Component says(String key, Object... values) {
        return Component.translatable("screen.slop_graves." + key, values);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        Offer offer = offer();
        graphics.drawString(font, title, x + 14, y + TOP + 5, TEXT);
        Component have = says("have", emeralds());
        // An emerald after it says of what.
        int at = x + WIDTH - 26 - font.width(have);
        graphics.drawString(font, have, at, y + TOP + 5, TEXT);
        small(graphics, new ItemStack(Items.EMERALD), x + WIDTH - 24, y + TOP + 3);

        fit(graphics, says("list"), x + LIST_X, y + 34, ROW_WIDTH, DIM);
        List<FormattedCharSequence> cause = font.split(offer.cause(), GOODS_WIDTH);
        for (int i = 0; i < Math.min(2, cause.size()); i++) {
            graphics.drawString(font, cause.get(i), x + GOODS_X, y + 35 + i * 10, TEXT);
        }
        fit(graphics, offer.where(), x + GOODS_X, y + 55, GOODS_WIDTH, DIM);
        slider(
                graphics,
                x + LIST_X + ROW_WIDTH - 3,
                LIST_Y,
                ROWS * ROW,
                scroll,
                ROWS,
                deal.offers().size());
        slider(
                graphics,
                x + GOODS_X + GOODS_WIDTH + 1,
                GOODS_Y,
                LINES * SLOT,
                goodsScroll,
                LINES,
                lines());

        ItemStack over = goods(graphics, mouseX, mouseY);
        below(graphics, offer);
        if (!over.isEmpty()) {
            boolean keys = stack >= 0;
            int slot = stack - goodsScroll * COLUMNS;
            graphics.renderTooltip(
                    font,
                    over,
                    keys ? x + GOODS_X + slot % COLUMNS * SLOT + 8 : mouseX,
                    keys ? y + GOODS_Y + slot / COLUMNS * SLOT + 8 : mouseY);
        }
    }

    /** The stacks in the grave. The one that is pointed at. */
    private ItemStack goods(GuiGraphics graphics, int mouseX, int mouseY) {
        ItemStack over = ItemStack.EMPTY;
        List<ItemStack> stacks = stacks();
        int x = left() + GOODS_X;
        int y = top() + GOODS_Y;
        for (int i = goodsScroll * COLUMNS;
                i < Math.min(stacks.size(), (goodsScroll + LINES) * COLUMNS);
                i++) {
            int slot = i - goodsScroll * COLUMNS;
            int left = x + slot % COLUMNS * SLOT + 1;
            int top = y + slot / COLUMNS * SLOT + 1;
            ItemStack one = stacks.get(i);
            graphics.renderItem(one, left, top);
            graphics.renderItemDecorations(font, one, left, top);
            boolean pointed =
                    stack >= 0
                            ? stack == i
                            : mouseX >= left - 1
                                    && mouseX < left + SLOT - 1
                                    && mouseY >= top - 1
                                    && mouseY < top + SLOT - 1;
            if (pointed) {
                graphics.fill(left, top, left + 16, top + 16, 200, 0x50D9B45A);
                over = one;
            }
        }
        return over;
    }

    private void below(GuiGraphics graphics, Offer offer) {
        int x = left();
        int y = top();
        Goods known = goods.get(offer.grave());
        Component also =
                known != null && known.more() > 0
                        ? says("more", known.more())
                        : known != null && known.stacks().isEmpty()
                                ? says("empty")
                                : offer.xp() > 0 ? says("xp", offer.xp()) : CommonComponents.EMPTY;
        fit(graphics, also, x + GOODS_X, y + 161, GOODS_WIDTH, DIM);

        // The price stands right above the button that takes it.
        Component price =
                offer.paid()
                        ? says("paid")
                        : offer.price() == 0 ? says("free") : says("price", offer.price());
        int color = offer.paid() || isEnough() ? GOLD : WARNING;
        int right = x + GOODS_X + GOODS_WIDTH;
        graphics.drawString(font, price, right - 92 - 8 - font.width(price), y + 180, color);

        Component note = deal.says();
        if (note.getString().isEmpty() && !offer.paid() && !isEnough()) {
            note = Component.translatable("deal.slop_graves.poor");
        } else if (note.getString().isEmpty() && deal.more() > 0) {
            note = says("older", deal.more());
        }
        List<FormattedCharSequence> lines = font.split(note, ROW_WIDTH + 2);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), x + LIST_X, y + 181 + i * 9, DIM);
        }
    }

    private void slider(
            GuiGraphics graphics, int x, int from, int high, int at, int shown, int all) {
        if (all > shown) {
            int y = top() + from + (high - 20) * at / (all - shown);
            part(graphics, x, y, PARTS, SLIDER_V, 4, 20);
        }
    }

    /** One line, cut off with dots if it is too long. */
    private void fit(GuiGraphics graphics, Component text, int x, int y, int wide, int color) {
        graphics.drawString(font, shortened(text, wide), x, y, color);
    }

    private String shortened(Component text, int wide) {
        String all = text.getString();
        return font.width(all) <= wide
                ? all
                : font.plainSubstrByWidth(all, wide - font.width("...")) + "...";
    }

    private static void small(GuiGraphics graphics, ItemStack item, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(0.75F, 0.75F, 1);
        graphics.renderItem(item, 0, 0);
        graphics.pose().popPose();
    }

    private static Component ago(int minutes) {
        return minutes < 1
                ? says("now")
                : minutes < 60
                        ? says("minutes", minutes)
                        : minutes < 60 * 48
                                ? says("hours", minutes / 60)
                                : says("days", minutes / 60 / 24);
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        if (stack >= 0 && stack < stacks().size()) {
            output.add(
                    NarratedElementType.TITLE,
                    says("item", stack + 1, stacks().size(), stacks().get(stack).getHoverName()));
            return;
        }
        super.updateNarrationState(output);
        Offer offer = offer();
        output.add(
                NarratedElementType.HINT,
                offer.cause(),
                offer.where(),
                offer.paid() ? says("paid") : says("price", offer.price()),
                deal.says());
        output.add(NarratedElementType.USAGE, says("hint"));
    }

    /** One of the graves in the list. */
    private final class Row extends AbstractButton {
        private final int place;

        Row(int place) {
            super(
                    left() + LIST_X,
                    top() + LIST_Y + place * ROW,
                    ROW_WIDTH,
                    ROW,
                    CommonComponents.EMPTY);
            this.place = place;
            visible = place < deal.offers().size();
        }

        private int index() {
            return scroll + place;
        }

        @Override
        public void onPress() {
            if (index() < deal.offers().size()) {
                pick(index());
            }
        }

        @Override
        public Component getMessage() {
            return index() < deal.offers().size()
                    ? deal.offers().get(index()).cause()
                    : CommonComponents.EMPTY;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
            if (index() >= deal.offers().size()) {
                return;
            }
            Offer offer = deal.offers().get(index());
            int look = index() == picked ? 2 : isHoveredOrFocused() ? 1 : 0;
            RenderSystem.enableBlend();
            part(graphics, getX(), getY(), PARTS, look * ROW, ROW_WIDTH, ROW);
            int wide = ROW_WIDTH - 10;
            fit(graphics, offer.cause(), getX() + 4, getY() + 3, wide, TEXT);
            Component price = offer.paid() ? says("paid") : Component.literal("" + offer.price());
            int right = getX() + ROW_WIDTH - 6 - (offer.paid() ? 0 : 9);
            int from = right - font.width(price);
            graphics.drawString(font, price, from, getY() + 12, GOLD);
            if (!offer.paid()) {
                graphics.pose().pushPose();
                graphics.pose().translate(right + 1, getY() + 12, 0);
                graphics.pose().scale(0.5F, 0.5F, 1);
                graphics.renderItem(new ItemStack(Items.EMERALD), 0, 0);
                graphics.pose().popPose();
            }
            fit(
                    graphics,
                    ago(offer.minutesAgo()),
                    getX() + 4,
                    getY() + 12,
                    from - getX() - 8,
                    look == 2 ? TEXT : DIM);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** Pays, or takes what is paid for. */
    private final class Buying extends AbstractButton {
        private static final int WIDE = 92;
        private static final int HIGH = 20;

        Buying() {
            super(
                    left() + GOODS_X + GOODS_WIDTH - WIDE,
                    top() + 174,
                    WIDE,
                    HIGH,
                    CommonComponents.EMPTY);
        }

        @Override
        public void onPress() {
            buy();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
            int look = waits || !isEnough() ? 2 : isHoveredOrFocused() ? 1 : 0;
            part(graphics, getX(), getY(), PARTS, BUTTON_V + look * HIGH, WIDE, HIGH);
            String text = shortened(getMessage(), WIDE - 16);
            graphics.drawString(
                    font,
                    text,
                    getX() + (WIDE - font.width(text)) / 2,
                    getY() + 6,
                    look == 2 ? DIM : 0xFFF2DE);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
