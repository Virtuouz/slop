package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.tree.CommandNode;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Players never read a tier of gear, nor its score (issue #330). Mobs have tiers, so the texts of
 * the mods about mobs may name them. The wiki has the same test of its own.
 */
public final class NoGearTierGameTest implements FabricGameTest {
    private static final Pattern TIER = Pattern.compile("(?i)\\btiers?\\b");
    private static final Pattern SCORE = Pattern.compile("(?i)\\bscores?\\b");
    private static final List<String> ABOUT_MOBS = List.of("slop_mob_affixes", "slop_bosses");

    @GameTest(template = EMPTY_STRUCTURE)
    public void noTextNamesOne(GameTestHelper helper) {
        Map<String, String> texts = texts();
        helper.assertTrue(texts.size() > 500, "Only " + texts.size() + " texts");
        texts.forEach((key, text) -> {
            if (ABOUT_MOBS.stream().noneMatch(key::contains)) {
                helper.assertFalse(TIER.matcher(text).find(), key + ": " + text);
            }
            // Operators may ask for it.
            if (!key.startsWith("commands.")) {
                helper.assertFalse(SCORE.matcher(text).find(), key + ": " + text);
            }
        });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noTooltipNamesOne(GameTestHelper helper) {
        Map<String, String> texts = texts();
        RandomSource random = RandomSource.create(330);
        int scored = 0;
        for (GearSource source : GearSource.values()) {
            for (String type : List.of("", "slop_armor:armor")) {
                for (int i = 0; i < 60; i++) {
                    LootRequest request =
                            new LootRequest(
                                    Optional.of(new ScoreRange(0, 265)),
                                    Optional.of(type)
                                            .filter(id -> !id.isEmpty())
                                            .map(ResourceLocation::parse),
                                    Optional.empty(),
                                    Optional.empty(),
                                    Optional.of(source));
                    for (ItemStack stack :
                            LootRequests.create(request, helper.getLevel(), null, random)) {
                        scored +=
                                Gear.score(stack, helper.getLevel().registryAccess()).isPresent()
                                        ? 1
                                        : 0;
                        tooltip(helper, stack, texts);
                    }
                }
            }
        }
        helper.assertTrue(scored > 600, "Only " + scored + " pieces with a score");
        helper.succeed();
    }

    private static void tooltip(GameTestHelper helper, ItemStack stack, Map<String, String> texts) {
        for (TooltipFlag flag : List.of(TooltipFlag.NORMAL, TooltipFlag.ADVANCED)) {
            for (Component line :
                    stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, flag)) {
                String read = read(line, texts);
                helper.assertFalse(
                        TIER.matcher(read).find() || SCORE.matcher(read).find(),
                        stack + ": " + read);
            }
        }
    }

    /** The keys and what stands behind them: a server knows no texts of the mods. */
    private static String read(Component text, Map<String, String> texts) {
        StringBuilder read = new StringBuilder();
        for (Component part : text.toFlatList()) {
            read.append(part.getString()).append(' ');
            if (part.getContents() instanceof TranslatableContents t) {
                read.append(t.getKey().replace('_', ' ')).append(' ');
                read.append(texts.getOrDefault(t.getKey(), "")).append(' ');
            }
        }
        return read.toString();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noCommandAsksForOne(GameTestHelper helper) {
        List<String> found = new ArrayList<>();
        for (String command : List.of("slopweapons", "sloparmor")) {
            CommandNode<?> node =
                    helper.getLevel()
                            .getServer()
                            .getCommands()
                            .getDispatcher()
                            .getRoot()
                            .getChild(command);
            helper.assertTrue(node != null, "No /" + command);
            helper.assertTrue(node.getChild("score") != null, "No /" + command + " score");
            search(node, command, found);
        }
        helper.assertTrue(found.isEmpty(), "" + found);
        helper.succeed();
    }

    private static void search(CommandNode<?> node, String path, List<String> found) {
        for (CommandNode<?> child : node.getChildren()) {
            String name = path + " " + child.getName();
            if (TIER.matcher(child.getName()).find()) {
                found.add(name);
            }
            search(child, name, found);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noRecipeOrAdvancementNamesOne(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        server.getRecipeManager()
                .getRecipes()
                .forEach(recipe -> {
                    if (ours(recipe.id())) {
                        none(helper, recipe.id().getPath().replace('_', ' '));
                        none(helper, recipe.value().getGroup().replace('_', ' '));
                    }
                });
        Map<String, String> texts = texts();
        server.getAdvancements()
                .getAllAdvancements()
                .forEach(advancement -> {
                    if (ours(advancement.id())) {
                        none(helper, advancement.id().getPath().replace('_', ' '));
                        advancement
                                .value()
                                .display()
                                .ifPresent(display -> {
                                    none(helper, read(display.getTitle(), texts));
                                    none(helper, read(display.getDescription(), texts));
                                });
                    }
                });
        helper.succeed();
    }

    private static boolean ours(ResourceLocation id) {
        return id.getNamespace().startsWith("slop_")
                && !ABOUT_MOBS.contains(id.getNamespace())
                && !id.getNamespace().endsWith("_test");
    }

    private static void none(GameTestHelper helper, String text) {
        helper.assertFalse(TIER.matcher(text).find(), text);
    }

    /** All English texts of our mods, by their keys. */
    private static Map<String, String> texts() {
        Map<String, String> texts = new HashMap<>();
        FabricLoader.getInstance().getAllMods().stream()
                .filter(mod -> mod.getMetadata().getId().startsWith("slop_"))
                .filter(mod -> !mod.getMetadata().getId().endsWith("_test"))
                .flatMap(mod -> mod.getRootPaths().stream())
                .map(root -> root.resolve("assets"))
                .filter(Files::isDirectory)
                .forEach(assets -> {
                    try (var folders = Files.list(assets)) {
                        for (Path folder : folders.toList()) {
                            Path file = folder.resolve("lang/en_us.json");
                            if (Files.exists(file)) {
                                JsonObject lang =
                                        JsonParser.parseString(Files.readString(file))
                                                .getAsJsonObject();
                                lang.entrySet()
                                        .forEach(e ->
                                                texts.put(e.getKey(), e.getValue().getAsString()));
                            }
                        }
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
        return texts;
    }
}
