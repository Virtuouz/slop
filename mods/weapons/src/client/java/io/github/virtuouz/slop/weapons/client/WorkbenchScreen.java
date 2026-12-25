package io.github.virtuouz.slop.weapons.client;

import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.Network;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.WorkbenchMenu;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries.Fitting;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * The weapon workbench: pick the blade or the handle, then a part, then swap; or pick a gem slot,
 * then set. It only shows and asks; the server decides.
 */
public final class WorkbenchScreen extends AbstractContainerScreen<WorkbenchMenu> {
    private static final ResourceLocation BACKGROUND =
            ResourceLocation.fromNamespaceAndPath(
                    SlopWeapons.MOD_ID, "textures/gui/weapon_workbench.png");
    private static final int ROWS = 4;
    private static final int TEXT = 0xE0D8C8;
    private static final int WARNING = 0xFF6A5A;

    private final List<Button> rows = new ArrayList<>();
    private Button bladeTab;
    private Button handleTab;
    private Button gemsTab;
    private Button swap;
    // Which end of the weapon the list shows, unless it shows the gems.
    private Part.Slot end = Part.Slot.BLADE;
    private boolean gems;
    private ResourceLocation picked;
    private int pickedGem = -1;
    private int scroll;

    public WorkbenchScreen(WorkbenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 214;
        inventoryLabelY = 121;
    }

    @Override
    protected void init() {
        super.init();
        bladeTab = tab("blade", 42, () -> show(false, Part.Slot.BLADE));
        handleTab = tab("handle", 85, () -> show(false, Part.Slot.HANDLE));
        gemsTab = tab("gems", 128, () -> show(true, end));
        rows.clear();
        for (int i = 0; i < ROWS; i++) {
            int row = i;
            rows.add(
                    addRenderableWidget(
                            Button.builder(Component.empty(), button -> pick(row))
                                    .bounds(leftPos + 42, topPos + 34 + 14 * i, 127, 14)
                                    .build()));
        }
        swap =
                addRenderableWidget(
                        Button.builder(
                                        Component.translatable("workbench.slop_weapons.swap"),
                                        button -> swap())
                                .bounds(leftPos + 7, topPos + 78, 32, 14)
                                .build());
        update();
    }

    private Button tab(String name, int x, Runnable chosen) {
        return addRenderableWidget(
                Button.builder(
                                Component.translatable("workbench.slop_weapons." + name),
                                button -> chosen.run())
                        .bounds(leftPos + x, topPos + 18, 41, 14)
                        .build());
    }

    private void show(boolean gemList, Part.Slot slot) {
        gems = gemList;
        end = slot;
        picked = null;
        pickedGem = -1;
        scroll = 0;
        update();
    }

    private ItemStack weapon() {
        return menu.getSlot(WorkbenchMenu.WEAPON).getItem();
    }

    private ItemStack payment() {
        return menu.getSlot(WorkbenchMenu.MATERIAL).getItem();
    }

    private ItemStack gem() {
        return menu.getSlot(WorkbenchMenu.GEM).getItem();
    }

    private int gemRows() {
        return Rework.gemRows(menu.registries(), weapon(), Network.shown().gemsPerWeapon());
    }

    /** The gem in the picked slot, which setting another one would break. */
    private Optional<ResourceLocation> old() {
        List<ResourceLocation> set = Weapons.data(weapon()).gems();
        return pickedGem >= 0 && pickedGem < set.size()
                ? Optional.of(set.get(pickedGem))
                : Optional.empty();
    }

    private List<Fitting> offered() {
        return Rework.offered(menu.registries(), weapon(), end);
    }

    private void pick(int row) {
        if (gems) {
            pickedGem = scroll + row;
            update();
            return;
        }
        List<Fitting> parts = offered();
        if (scroll + row < parts.size()) {
            picked = parts.get(scroll + row).id();
            update();
        }
    }

    private void swap() {
        if (gems) {
            if (pickedGem >= 0) {
                minecraft.gameMode.handleInventoryButtonClick(
                        menu.containerId, WorkbenchMenu.GEM_BUTTONS + pickedGem);
                pickedGem = -1;
                update();
            }
            return;
        }
        int button = Rework.parts(menu.registries()).indexOf(picked);
        if (button >= 0) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        }
    }

    @Override
    protected void containerTick() {
        update();
    }

    /** Brings the buttons in line with what lies in the slots. */
    private void update() {
        bladeTab.setMessage(tabName("blade", !gems && end == Part.Slot.BLADE));
        handleTab.setMessage(tabName("handle", !gems && end == Part.Slot.HANDLE));
        gemsTab.setMessage(tabName("gems", gems));
        swap.setMessage(line(!gems ? "swap" : old().isPresent() ? "break" : "set"));
        if (gems) {
            updateGems();
            return;
        }
        List<Fitting> parts = offered();
        scroll = Math.max(0, Math.min(scroll, parts.size() - ROWS));
        // The weapon changed, or the swap is done.
        if (parts.stream().noneMatch(part -> part.id().equals(picked))
                || Rework.fitted(weapon(), end).equals(Optional.ofNullable(picked))) {
            picked = null;
        }
        for (int i = 0; i < ROWS; i++) {
            Button row = rows.get(i);
            row.visible = scroll + i < parts.size();
            if (!row.visible) {
                continue;
            }
            Fitting part = parts.get(scroll + i);
            Component name = Rework.name(part.id());
            boolean fitted = Rework.fitted(weapon(), end).equals(Optional.of(part.id()));
            Optional<Component> refusal =
                    Rework.shownPartRefusal(menu.registries(), weapon(), part.id());
            row.active = refusal.isEmpty();
            row.setMessage(fitted ? line("fitted", name) : marked(name, part.id().equals(picked)));
            MutableComponent about = about(part.part());
            refusal.ifPresent(reason -> about.append("\n").append(reason));
            row.setTooltip(Tooltip.create(about));
        }
        swap.active =
                picked != null
                        && Rework.shownPartRefusal(menu.registries(), weapon(), picked).isEmpty()
                        && Rework.payRefusal(menu.registries(), weapon(), payment()).isEmpty();
    }

    private void updateGems() {
        int count = gemRows();
        scroll = Math.max(0, Math.min(scroll, count - ROWS));
        if (pickedGem >= count) {
            pickedGem = -1;
        }
        List<ResourceLocation> set = Weapons.data(weapon()).gems();
        for (int i = 0; i < ROWS; i++) {
            Button row = rows.get(i);
            int slot = scroll + i;
            row.visible = slot < count;
            if (!row.visible) {
                continue;
            }
            row.active = true;
            Component name =
                    slot < set.size()
                            ? line("gem.full", slot + 1, GearTooltip.gemName(set.get(slot)))
                            : line("gem.empty", slot + 1);
            row.setMessage(slot == pickedGem ? lit(name) : name);
            row.setTooltip(slot < set.size() ? Tooltip.create(about(set.get(slot))) : null);
        }
        swap.setTooltip(
                old().filter(old -> !gem().isEmpty())
                        .map(old ->
                                Tooltip.create(
                                        line(
                                                "gem.breaks.about",
                                                GearTooltip.gemName(old),
                                                gem().getHoverName())))
                        .orElse(null));
        swap.active =
                pickedGem >= 0
                        && Rework.shownGemRefusal(menu.registries(), weapon(), gem(), pickedGem)
                                .isEmpty();
    }

    private Component about(ResourceLocation id) {
        MutableComponent about = Component.empty();
        WeaponRegistries.get(menu.registries(), WeaponRegistries.GEMS, id)
                .ifPresent(data -> {
                    List<Component> lines = data.behavior().describe();
                    for (int i = 0; i < lines.size(); i++) {
                        about.append(i == 0 ? "" : "\n").append(lines.get(i));
                    }
                });
        return about;
    }

    private static Component tabName(String key, boolean chosen) {
        return chosen ? lit(line(key)) : line(key);
    }

    private static Component lit(Component name) {
        return name.copy().withStyle(ChatFormatting.UNDERLINE, ChatFormatting.GOLD);
    }

    private static Component marked(Component name, boolean chosen) {
        return chosen ? line("selected", name) : name;
    }

    private static MutableComponent about(Part part) {
        List<Component> lines = new ArrayList<>();
        if (part.speedFactor() != 1) {
            lines.add(line("speed", number(part.speedFactor())));
        }
        if (part.reach() > 0) {
            lines.add(line("reach", number(part.reach())));
        }
        if (part.share() > 0) {
            lines.add(line("share", number(part.share() * 100)));
        }
        if (lines.isEmpty()) {
            lines.add(line("plain"));
        }
        MutableComponent about = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            about.append(i == 0 ? "" : "\n").append(lines.get(i));
        }
        return about;
    }

    private static Component line(String key, Object... values) {
        return Component.translatable("workbench.slop_weapons." + key, values);
    }

    private static String number(double value) {
        String text = String.format(java.util.Locale.ROOT, "%.2f", value);
        return text.replaceAll("\\.?0+$", "");
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if ((gems ? gemRows() : offered().size()) > ROWS && vertical != 0) {
            scroll -= (int) Math.signum(vertical);
            update();
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float delta, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        graphics.drawString(
                font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);

        Component status;
        int color = TEXT;
        if (weapon().isEmpty()) {
            status = line("insert");
        } else if (gems) {
            Optional<Component> refusal =
                    gemRows() == 0
                            ? Optional.of(line("gem.no_gem_slot"))
                            : pickedGem < 0
                                    ? Optional.empty()
                                    : Rework.shownGemRefusal(
                                            menu.registries(), weapon(), gem(), pickedGem);
            if (refusal.isPresent()) {
                status = refusal.get();
                color = WARNING;
            } else if (pickedGem < 0) {
                status = line("gem.pick");
            } else if (old().isPresent()) {
                // Said before the button is pressed.
                status = line("gem.breaks", GearTooltip.gemName(old().get()));
                color = WARNING;
            } else {
                status = line("gem.ready", gem().getHoverName());
            }
        } else {
            Optional<Component> refusal =
                    picked == null
                            ? Optional.empty()
                            : Rework.shownPartRefusal(menu.registries(), weapon(), picked)
                                    .or(() ->
                                            Rework.payRefusal(
                                                    menu.registries(), weapon(), payment()));
            if (refusal.isPresent()) {
                status = refusal.get();
                color = WARNING;
            } else if (picked == null) {
                status = line("pick");
            } else {
                status = ready();
            }
        }
        List<FormattedCharSequence> lines = font.split(status, imageWidth - 20);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), 10, 95 + 10 * i, color, false);
        }
    }

    /** What the swap will do, said before it is done. */
    private Component ready() {
        Optional<ResourceLocation> old = Rework.fitted(weapon(), end);
        int cost = Rework.cost(menu.registries(), weapon()).orElse(0);
        if (old.isEmpty()) {
            return line("ready.nothing");
        }
        return cost == 0
                ? line("ready.free", Rework.name(old.get()))
                : line("ready", Rework.name(old.get()), cost, payment().getHoverName());
    }
}
