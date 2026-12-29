package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.weapons.impl.OtherTooltip;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Weapons as an earlier version saved them: {@code saved-weapons.snbt} was written before rarity,
 * effects, gems and rolls moved to the core. Each must load and save again exactly as it is, and
 * still be the same weapon: the same numbers, effects, gems and tooltip.
 *
 * <p>The file is never rewritten to make this pass. A change of the shipped data may change what
 * stands next to an item, but never the item. Since materials have a price (issue #305), those of
 * bone do a tenth less damage and give armor, and nothing else about them differs. The place on the
 * power curve that the file says too is what the effects go by, so it is checked with them.
 */
public final class SavedWeaponsGameTest implements FabricGameTest {
    private static final String FILE = "/saved-weapons.snbt";

    @GameTest(template = EMPTY_STRUCTURE)
    public void savedWeaponsLoadAndSaveTheSame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ListTag weapons = read().getList("weapons", Tag.TAG_COMPOUND);
        helper.assertTrue(weapons.size() > 80, "Only " + weapons.size() + " weapons");
        int bones = 0;
        for (int i = 0; i < weapons.size(); i++) {
            CompoundTag saved = weapons.getCompound(i);
            String name = saved.getString("name");
            CompoundTag item = saved.getCompound("item");
            ItemStack stack = ItemStack.parse(level.registryAccess(), item).orElseThrow();
            same(helper, name + " saved again", item, stack.save(level.registryAccess()));
            CompoundTag now = describe(level, stack);
            if (stack.getItem() instanceof WeaponItem && !stack.has(WeaponComponent.PREVIEW)) {
                withoutNewNumbers(helper, name, saved, now);
            }
            if (item.toString().contains("material:\"slop_weapons:bone\"")
                    && !Weapons.isBroken(stack)) {
                asBeforeBonesPrice(helper, name, saved, now);
                bones++;
            }
            withoutTier(saved, level.registryAccess());
            // #527: Shade no longer names the old V binding. The slot is added by the client.
            ListTag lines = saved.getList("tooltip", Tag.TAG_STRING);
            for (int line = 0; line < lines.size(); line++) {
                String old = lines.getString(line);
                if (old.contains("gem.slop_weapons.left_behind_shade.1")) {
                    lines.set(
                            line,
                            StringTag.valueOf(
                                    old.replace(
                                            ",\"with\":[{\"keybind\":\"key.slop_weapons.skill\"}]",
                                            "")));
                }
            }
            for (String key : now.getAllKeys()) {
                same(helper, name + " " + key, saved.get(key), now.get(key));
            }
        }
        helper.assertTrue(bones > 20, "Only " + bones + " of bone");
        helper.succeed();
    }

    /**
     * The tooltip says reach and durability since issue #329, and no longer in vanilla's line what
     * is added to the reach. Without Slop Combat there is no block.
     */
    private static void withoutNewNumbers(
            GameTestHelper helper, String name, CompoundTag saved, CompoundTag now) {
        ListTag lines = now.getList("tooltip", Tag.TAG_STRING);
        for (String number : List.of("reach", "durability")) {
            helper.assertTrue(
                    lines.removeIf(line ->
                            line.getAsString().contains("tooltip.slop_weapons.base." + number)),
                    name + " doesn't say its " + number);
        }
        saved.getList("tooltip", Tag.TAG_STRING)
                .removeIf(line ->
                        line.getAsString()
                                .contains("attribute.name.player.entity_interaction_range"));
    }

    /** Since issue #330 the first line says only the rarity, and there is none without one. */
    private static void withoutTier(CompoundTag saved, RegistryAccess registries) {
        ListTag lines = saved.getList("tooltip", Tag.TAG_STRING);
        for (int i = lines.size() - 1; i >= 0; i--) {
            if (!lines.getString(i).contains("tooltip.slop_weapons.tier")) {
                continue;
            }
            Component line = Component.Serializer.fromJson(lines.getString(i), registries);
            List<Component> rest = new ArrayList<>(line.getSiblings());
            if (rest.isEmpty()) {
                lines.remove(i);
                continue;
            }
            // The dash after the tier is gone too.
            if (rest.getFirst().getString().equals(" - ")) {
                rest.removeFirst();
            } else {
                rest.set(0, Component.literal("???"));
            }
            MutableComponent now = Component.empty().withStyle(line.getStyle());
            rest.forEach(now::append);
            lines.set(i, StringTag.valueOf(json(now, registries)));
        }
    }

    /** Checks what bone changes, and puts back what was there before. */
    private static void asBeforeBonesPrice(
            GameTestHelper helper, String name, CompoundTag saved, CompoundTag now) {
        ListTag before = modifiers(saved);
        ListTag after = modifiers(now);
        for (String gives : List.of("armor", "knockback_resistance")) {
            helper.assertTrue(
                    after.removeIf(modifier ->
                            ((CompoundTag) modifier)
                                    .getString("type")
                                    .equals("minecraft:generic." + gives)),
                    name + " gives no " + gives);
        }
        for (int i = 0; i < before.size(); i++) {
            CompoundTag was = before.getCompound(i);
            CompoundTag is = after.getCompound(i);
            if (was.getString("id").equals("minecraft:base_attack_damage")) {
                // With what a player does without a weapon.
                double wanted = (was.getDouble("amount") + 1) * 0.9 - 1;
                helper.assertTrue(
                        Math.abs(is.getDouble("amount") - wanted) < 1e-9,
                        name + ": " + is + " instead of " + wanted);
                is.putDouble("amount", was.getDouble("amount"));
            }
        }

        ListTag lines = now.getList("tooltip", Tag.TAG_STRING);
        ListTag old = saved.getList("tooltip", Tag.TAG_STRING);
        lines.removeIf(line ->
                line.getAsString().contains("attribute.name.generic.armor")
                        || line.getAsString()
                                .contains("attribute.name.generic.knockback_resistance"));
        for (int i = 0; i < Math.min(lines.size(), old.size()); i++) {
            if (lines.getString(i).contains("attribute.name.generic.attack_damage")
                    || lines.getString(i).contains("tooltip.slop_weapons.enchanted_damage")) {
                lines.set(i, old.get(i));
            }
        }
    }

    private static ListTag modifiers(CompoundTag described) {
        return described
                .getCompound("refreshed")
                .getCompound("components")
                .getCompound("minecraft:attribute_modifiers")
                .getList("modifiers", Tag.TAG_COMPOUND);
    }

    private static void same(GameTestHelper helper, String what, Tag before, Tag after) {
        // NBT's own text has every type and every digit, with the keys sorted.
        helper.assertTrue(
                before.toString().equals(after.toString()),
                what + ": was " + before + ", is " + after);
    }

    /** What the weapon is after a tick in an inventory, and what a player reads about it. */
    static CompoundTag describe(ServerLevel level, ItemStack stack) {
        RegistryAccess registries = level.registryAccess();
        ItemStack ticked = stack.copy();
        Weapons.refresh(ticked, registries);
        CompoundTag found = new CompoundTag();
        found.put("refreshed", ticked.save(registries));
        ListTag effects = new ListTag();
        Weapons.effects(ticked, registries)
                .forEach(effect ->
                        effects.add(
                                StringTag.valueOf(
                                        effect.id()
                                                + " "
                                                + effect.strength()
                                                + " "
                                                + effect.asleep()
                                                        .map(reason -> json(reason, registries))
                                                        .orElse("awake"))));
        found.put("effects", effects);
        ListTag sockets = new ListTag();
        Gems.sockets(registries, List.of(ticked, ItemStack.EMPTY), 2, 2)
                .getFirst()
                .forEach(socket ->
                        sockets.add(
                                StringTag.valueOf(
                                        socket.id()
                                                + " "
                                                + socket.asleep()
                                                        .map(reason -> json(reason, registries))
                                                        .orElse("awake"))));
        found.put("sockets", sockets);
        List<Component> lines =
                ticked.getItem() instanceof WeaponItem
                        ? ticked.getTooltipLines(
                                Item.TooltipContext.of(level), null, TooltipFlag.NORMAL)
                        : OtherTooltip.lines(ticked, registries, Optional.empty());
        ListTag tooltip = new ListTag();
        lines.forEach(line -> tooltip.add(StringTag.valueOf(json(line, registries))));
        found.put("tooltip", tooltip);
        return found;
    }

    private static String json(Component component, RegistryAccess registries) {
        return Component.Serializer.toJson(component, registries);
    }

    private static CompoundTag read() {
        try (InputStream in = SavedWeaponsGameTest.class.getResourceAsStream(FILE)) {
            return TagParser.parseTag(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
}
