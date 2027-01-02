package io.github.virtuouz.slop.core.api.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

/**
 * Writes the settings with their defaults and the commands of all mods to {@code
 * wiki/facts/settings.json} and {@code commands.json}. The wiki is built without Java, so the files
 * are committed. In this package because the defaults of a settings file are nobody else's concern.
 */
public final class WikiFactsGameTest implements FabricGameTest {
    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String OURS = "io.github.virtuouz.slop.";

    @GameTest(template = EMPTY_STRUCTURE)
    public void settingsInTheWikiAreUpToDate(GameTestHelper helper)
            throws IOException, ReflectiveOperationException {
        loadThoseOfPlayers();
        Map<String, JsonElement> files = new TreeMap<>();
        for (ConfigFile<?> file : ConfigFile.all()) {
            files.put(file.modId(), file.defaults());
        }
        // These stand alone, without the core's settings files.
        Path folder = Files.createTempDirectory("slop-wiki");
        Path poi = folder.resolve("slop_poi.json");
        Path biomes = folder.resolve("slop_biomes.json");
        Path biomesClient = folder.resolve("slop_biomes_client.json");
        Path tooltips = folder.resolve("slop_tooltips.json");
        Path titles = folder.resolve("slop_titles.json");
        io.github.virtuouz.slop.titles.impl.Settings.load(titles);
        io.github.virtuouz.slop.poi.impl.Settings.load(poi);
        io.github.virtuouz.slop.biomes.Settings.load(biomes);
        io.github.virtuouz.slop.biomes.atmosphere.AtmosphereSettings.load(biomesClient);
        io.github.virtuouz.slop.tooltips.impl.Settings.load(tooltips);
        for (Path file : List.of(poi, biomes, biomesClient, titles, tooltips)) {
            String name = file.getFileName().toString().replace(".json", "");
            files.put(name, JsonParser.parseString(Files.readString(file)));
            Files.delete(file);
        }
        Files.delete(folder);
        JsonObject facts = new JsonObject();
        files.forEach((name, defaults) -> facts.add(name, sorted(defaults)));
        compare(helper, "settings.json", facts);
        helper.succeed();
    }

    /** Settings of players' own games, which a server never reads. */
    private static void loadThoseOfPlayers() throws IOException, ReflectiveOperationException {
        List<Path> sources;
        Path mods = Path.of(System.getProperty("slop.wiki.mods"));
        // Formatting tasks can leave copies of client sources under a module's build directory.
        var client =
                mods.getFileSystem()
                        .getPathMatcher("glob:*/src/client/java/**/ClientSettings.java");
        try (Stream<Path> files = Files.walk(mods)) {
            sources = files.filter(file -> client.matches(mods.relativize(file))).toList();
        }
        for (Path source : sources) {
            String path = source.toString().replace('\\', '/').replace('/', '.');
            Class<?> settings =
                    Class.forName(
                            path.substring(path.indexOf(OURS), path.length() - ".java".length()));
            Method load = settings.getDeclaredMethod("load");
            load.setAccessible(true);
            load.invoke(null);
        }
    }

    /** Some settings are kept in maps without an order. */
    private static JsonElement sorted(JsonElement json) {
        if (!json.isJsonObject()) {
            return json;
        }
        JsonObject sorted = new JsonObject();
        json.getAsJsonObject().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> sorted.add(entry.getKey(), sorted(entry.getValue())));
        return sorted;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void commandsInTheWikiAreUpToDate(GameTestHelper helper) throws IOException {
        MinecraftServer server = helper.getLevel().getServer();
        CommandDispatcher<CommandSourceStack> mods = new CommandDispatcher<>();
        CommandRegistrationCallback.EVENT
                .invoker()
                .register(
                        mods,
                        CommandBuildContext.simple(
                                server.registryAccess(), server.getWorldData().enabledFeatures()),
                        Commands.CommandSelection.ALL);
        JsonArray commands = new JsonArray();
        for (CommandNode<CommandSourceStack> root : children(mods.getRoot())) {
            String mod = mod(root);
            if (mod != null) {
                JsonObject one = node(root, server.createCommandSourceStack(), 0);
                one.addProperty("mod", mod);
                commands.add(one);
            }
        }
        compare(helper, "commands.json", commands);
        helper.succeed();
    }

    /** The folder of the mod whose code runs the command, or null if it isn't ours. */
    private static String mod(CommandNode<CommandSourceStack> node) {
        Command<CommandSourceStack> command = node.getCommand();
        if (command != null) {
            String name = command.getClass().getName();
            if (!name.startsWith(OURS)) {
                return null;
            }
            String mod = name.substring(OURS.length(), name.indexOf('.', OURS.length()));
            return mod.equals("mobaffixes") ? "mob-affixes" : mod;
        }
        for (CommandNode<CommandSourceStack> child : node.getChildren()) {
            String mod = mod(child);
            if (mod != null) {
                return mod;
            }
        }
        return null;
    }

    private static List<CommandNode<CommandSourceStack>> children(
            CommandNode<CommandSourceStack> node) {
        return node.getChildren().stream()
                .sorted(Comparator.comparing(CommandNode::getName))
                .toList();
    }

    /**
     * @param above the operator level that what leads here needs
     */
    private static JsonObject node(
            CommandNode<CommandSourceStack> node, CommandSourceStack source, int above) {
        int level = above;
        while (level <= Commands.LEVEL_OWNERS && !node.canUse(source.withPermission(level))) {
            level++;
        }
        JsonObject one = new JsonObject();
        one.addProperty("name", node.getName());
        one.addProperty("argument", node instanceof ArgumentCommandNode);
        one.addProperty("level", level);
        one.addProperty("runs", node.getCommand() != null);
        JsonArray then = new JsonArray();
        for (CommandNode<CommandSourceStack> child : children(node)) {
            then.add(node(child, source, level));
        }
        one.add("then", then);
        return one;
    }

    private static void compare(GameTestHelper helper, String name, JsonElement facts)
            throws IOException {
        Path file = Path.of(System.getProperty("slop.wiki.facts"), name);
        String now = GSON.toJson(facts) + "\n";
        String before = Files.exists(file) ? Files.readString(file) : "";
        if (!now.equals(before)) {
            Files.writeString(file, now);
        }
        helper.assertTrue(
                now.equals(before), "wiki/facts/" + name + " was old. It is new now: commit it");
    }
}
