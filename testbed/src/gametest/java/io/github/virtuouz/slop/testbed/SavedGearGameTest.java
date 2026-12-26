package io.github.virtuouz.slop.testbed;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.TreeSet;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Weapons and armor from {@code saved-gear.snbt}, which the version before issue #330 rolled and
 * saved, of all five tiers and all sources. Each loads and saves again as it is, and does the same.
 * The file is never rewritten to make this pass.
 */
public final class SavedGearGameTest implements FabricGameTest {
    private static final String FILE = "/saved-gear.snbt";

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatPlayersOwnStaysAsStrong(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ListTag gear = read().getList("gear", Tag.TAG_COMPOUND);
        helper.assertTrue(gear.size() > 60, "Only " + gear.size());
        for (int i = 0; i < gear.size(); i++) {
            CompoundTag saved = gear.getCompound(i);
            CompoundTag item = saved.getCompound("item");
            String name = saved.getString("name") + ": " + item;
            ItemStack stack = ItemStack.parse(registries, item).orElseThrow();
            if (stack.getItem() instanceof WeaponItem) {
                Weapons.refresh(stack, registries);
            }
            helper.assertTrue(
                    stack.save(registries).equals(item),
                    name + " became " + stack.save(registries));
            helper.assertTrue(
                    stack.getMaxDamage() == saved.getInt("max_damage"),
                    name + " lasts " + stack.getMaxDamage());
            String modifiers = modifiers(stack);
            helper.assertTrue(
                    modifiers.equals(saved.getString("modifiers")), name + " has " + modifiers);
            helper.assertTrue(Gear.score(stack, registries).orElse(0) > 0, name + " has no score");
        }
        helper.succeed();
    }

    private static String modifiers(ItemStack stack) {
        TreeSet<String> all = new TreeSet<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            stack.forEachModifier(
                    slot,
                    (attribute, modifier) ->
                            all.add(
                                    slot.getName()
                                            + " "
                                            + attribute.getRegisteredName()
                                            + " "
                                            + modifier.id()
                                            + " "
                                            + modifier.amount()
                                            + " "
                                            + modifier.operation()));
        }
        return String.join(";", all);
    }

    private static CompoundTag read() {
        try (InputStream in = SavedGearGameTest.class.getResourceAsStream(FILE)) {
            return TagParser.parseTag(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
}
