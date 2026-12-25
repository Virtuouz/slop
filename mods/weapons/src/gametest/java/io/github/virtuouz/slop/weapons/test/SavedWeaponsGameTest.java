package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.weapons.impl.OtherTooltip;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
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
 * stands next to an item, but never the item.
 */
public final class SavedWeaponsGameTest implements FabricGameTest {
    private static final String FILE = "/saved-weapons.snbt";

    @GameTest(template = EMPTY_STRUCTURE)
    public void savedWeaponsLoadAndSaveTheSame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ListTag weapons = read().getList("weapons", Tag.TAG_COMPOUND);
        helper.assertTrue(weapons.size() > 80, "Only " + weapons.size() + " weapons");
        for (int i = 0; i < weapons.size(); i++) {
            CompoundTag saved = weapons.getCompound(i);
            String name = saved.getString("name");
            CompoundTag item = saved.getCompound("item");
            ItemStack stack = ItemStack.parse(level.registryAccess(), item).orElseThrow();
            same(helper, name + " saved again", item, stack.save(level.registryAccess()));
            CompoundTag now = describe(level, stack);
            for (String key : now.getAllKeys()) {
                same(helper, name + " " + key, saved.get(key), now.get(key));
            }
        }
        helper.succeed();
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
        found.putDouble("score", Weapons.score(ticked, registries));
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
