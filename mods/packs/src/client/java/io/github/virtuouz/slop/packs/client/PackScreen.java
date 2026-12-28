package io.github.virtuouz.slop.packs.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.packs.SlopPacks;
import io.github.virtuouz.slop.packs.impl.PackLook;
import io.github.virtuouz.slop.packs.impl.PackMenu;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What is in the pack, and beside it how the pack looks on the player's back. */
final class PackScreen extends AbstractContainerScreen<PackMenu> {
    private static final ResourceLocation PICTURE = SlopPacks.id("textures/gui/pack.png");
    private static final int TEXT = 0xE0D8C8;
    private static final int QUIET = 0xA59A88;

    private static final int WIDTH = 176;
    private static final int TOP = 17;
    private static final int BOTTOM = 97;

    // The panel on the left, and its parts in the picture.
    private static final int PANEL = 80;
    private static final int EDGE = 24;
    private static final int MIDDLE = 8;
    private static final int BUTTON = 13;

    // A little of the side shows how far a pack stands out.
    private static final float TURNED = 335;

    private static final float MOST_SIZE = 46;
    // The pack is on one side of the player then, and both together are in the middle.
    private static final float ASIDE = 0.1F;

    private final Map<PackLook, Button> looks = new EnumMap<>(PackLook.class);

    PackScreen(PackMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = TOP + menu.opened().rows() * PackMenu.SLOT + BOTTOM;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        // The window and the panel together are in the middle.
        leftPos += PANEL / 2;
        int y = topPos + imageHeight - 8 - BUTTON;
        addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        menu.opened().worn()
                                                ? "screen.slop_packs.take_off"
                                                : "screen.slop_packs.put_on"),
                                button ->
                                        minecraft.gameMode.handleInventoryButtonClick(
                                                menu.containerId, PackMenu.WEAR))
                        .bounds(left() + 8, y, PANEL - 16, BUTTON)
                        .build());
        y -= 4;
        for (PackLook look : PackLook.values()) {
            looks.put(
                    look,
                    addRenderableWidget(
                            Button.builder(
                                            Component.translatable(
                                                    "screen.slop_packs."
                                                            + look.getSerializedName()),
                                            button -> choose(look))
                                    .tooltip(
                                            Tooltip.create(
                                                    Component.translatable(
                                                            "screen.slop_packs.everyone")))
                                    .bounds(
                                            left() + 8,
                                            y - BUTTON * (3 - look.ordinal()),
                                            PANEL - 16,
                                            BUTTON)
                                    .build()));
        }
        showChosen();
    }

    private int left() {
        return leftPos - PANEL;
    }

    private void choose(PackLook look) {
        ClientSettings.choose(look);
        showChosen();
    }

    /** The chosen one can't be pressed again. */
    private void showChosen() {
        looks.forEach((look, button) -> button.active = look != ClientSettings.get().look());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (hoveredSlot != null
                && !hoveredSlot.hasItem()
                && menu.opened().unread().contains(hoveredSlot.index)) {
            graphics.renderTooltip(
                    font, Component.translatable("screen.slop_packs.unread"), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int rows = menu.opened().rows();
        graphics.blit(PICTURE, leftPos, topPos, 0, 0, WIDTH, TOP);
        for (int row = 0; row < rows; row++) {
            graphics.blit(PICTURE, leftPos, topPos + TOP + row * PackMenu.SLOT, 0, TOP, WIDTH, 18);
        }
        graphics.blit(PICTURE, leftPos, topPos + imageHeight - BOTTOM, 0, TOP + 18, WIDTH, BOTTOM);

        graphics.blit(PICTURE, left(), topPos, WIDTH, 0, PANEL, EDGE);
        int down = topPos + EDGE;
        int end = topPos + imageHeight - EDGE;
        while (down < end) {
            int high = Math.min(MIDDLE, end - down);
            graphics.blit(PICTURE, left(), down, WIDTH, EDGE, PANEL, high);
            down += high;
        }
        graphics.blit(PICTURE, left(), end, WIDTH, EDGE + MIDDLE, PANEL, EDGE);

        for (Slot slot : menu.slots) {
            boolean shut = slot.index < rows * 9 && slot.index >= menu.opened().open();
            if (menu.opened().unread().contains(slot.index) && slot.index < rows * 9) {
                board(graphics, slot, 18);
            } else if (shut && !slot.hasItem()) {
                board(graphics, slot, 0);
            }
        }
        preview(graphics);
    }

    private void board(GuiGraphics graphics, Slot slot, int u) {
        graphics.blit(PICTURE, leftPos + slot.x - 1, topPos + slot.y - 1, u, 140, 18, 18);
    }

    /** The player from behind, with this pack, whether it is worn already or not. */
    private void preview(GuiGraphics graphics) {
        var player = minecraft.player;
        int top = topPos + 18;
        int bottom = looks.get(PackLook.FULL).getY() - 3;
        graphics.fill(left() + 8, top, left() + PANEL - 8, bottom, 0xFF0D0B0A);
        graphics.enableScissor(left() + 8, top, left() + PANEL - 8, bottom);
        float body = player.yBodyRot;
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        float headBefore = player.yHeadRotO;
        float head = player.yHeadRot;
        player.yBodyRot = TURNED;
        player.setYRot(TURNED);
        player.setXRot(0);
        player.yHeadRot = TURNED;
        player.yHeadRotO = TURNED;
        float size = Math.min(MOST_SIZE, (bottom - top) / 2.4F);
        try {
            SeenPacks.preview(
                    menu.opened().kind(),
                    ClientSettings.get().look(),
                    () ->
                            InventoryScreen.renderEntityInInventory(
                                    graphics,
                                    left() + PANEL / 2F - ASIDE * size,
                                    (top + bottom) / 2F,
                                    size / player.getScale(),
                                    new Vector3f(0, player.getBbHeight() / 2 + 0.05F, 0),
                                    new Quaternionf().rotateZ((float) Math.PI),
                                    null,
                                    player));
        } finally {
            player.yBodyRot = body;
            player.setYRot(yaw);
            player.setXRot(pitch);
            player.yHeadRotO = headBefore;
            player.yHeadRot = head;
            graphics.disableScissor();
        }
    }

    @Override
    protected void renderSlot(GuiGraphics graphics, Slot slot) {
        super.renderSlot(graphics, slot);
        if (PackMenu.locked(slot)) {
            graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 200, 0xA0120E0C);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        graphics.drawString(
                font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, QUIET, false);
        Component look = Component.translatable("screen.slop_packs.look");
        graphics.drawString(font, look, -PANEL / 2 - font.width(look) / 2, 7, QUIET, false);
    }

    /** The key that opens it also closes it. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (SlopPacksClient.OPEN.matches(key, scan) && InputConstants.UNKNOWN.getValue() != key) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** A click on the panel doesn't throw what is on the cursor. */
    @Override
    protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        return super.hasClickedOutside(x, y, left, top, button)
                && (x < left() || x >= left || y < top || y >= top + imageHeight);
    }
}
