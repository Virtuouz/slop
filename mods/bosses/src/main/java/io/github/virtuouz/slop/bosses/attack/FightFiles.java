package io.github.virtuouz.slop.bosses.attack;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.FightLayers.Layer;
import io.github.virtuouz.slop.bosses.attack.FightLayers.Stack;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.core.api.config.ConfigReload;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/**
 * The files that say what each boss has: {@code data/<namespace>/boss_fight/<boss>.json} of the mod
 * and of all data packs, and over them the server owner's {@code
 * config/slop_bosses/fights/<boss>.json}. Mistakes are told to operators in the game too.
 */
public final class FightFiles implements SimpleSynchronousResourceReloadListener {
    private static final FileToIdConverter FILES = FileToIdConverter.json("boss_fight");
    private static final int USUAL_PHASES = 3;
    private static final int TOLD = 5;

    /** Settings from before a boss had a file. */
    private record Older(ResourceLocation fight, String name, Supplier<JsonObject> settings) {}

    private static final List<Older> OLDER = new ArrayList<>();

    private static Map<ResourceLocation, List<Layer>> packs = Map.of();
    private static Map<ResourceLocation, List<Layer>> layers = Map.of();
    private static Map<ResourceLocation, FightRules> fights = Map.of();
    private static List<String> mistakes = List.of();

    private FightFiles() {}

    public static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new FightFiles());
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register(
                (server, resources, success) -> tell(server));
        ConfigReload.EVENT.register(source -> {
            read();
            tell(source.getServer());
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (isOperator(handler.getPlayer())) {
                tell(handler.getPlayer());
            }
        });
    }

    /**
     * For a boss whose numbers were somewhere else before it had a file: what a server's owner
     * changed there still counts. It lies over the packs, and under the owner's own file. While the
     * mod starts.
     *
     * @param name where that is, for {@code attacks show} and for mistakes
     * @param changes in the form of the boss's file, or empty. Asked with each reload
     */
    public static void carryOver(
            ResourceLocation fight, String name, Supplier<JsonObject> changes) {
        OLDER.add(new Older(fight, name, changes));
    }

    /** What a boss has, or null if there is no file for it that can be read. */
    @Nullable
    public static FightRules get(ResourceLocation fight) {
        return fights.get(fight);
    }

    /** What is wrong with the files now. Those with a mistake aren't used. */
    public static List<String> mistakes() {
        return mistakes;
    }

    /**
     * The rules of a fight with one more layer over the others, for a single boss. For tests, with
     * {@link Attacks#setRules}.
     *
     * @throws JsonParseException if there is a mistake in it
     */
    public static FightRules with(ResourceLocation fight, String json) {
        List<Layer> all = new ArrayList<>(layers.getOrDefault(fight, List.of()));
        all.add(new Layer("test", JsonParser.parseString(json)));
        Stack stack = FightLayers.read(all, reader(fight));
        if (stack.rules() == null || !stack.mistakes().isEmpty()) {
            throw new JsonParseException(String.join("\n", stack.mistakes()));
        }
        return stack.rules();
    }

    private static FightReader reader(ResourceLocation fight) {
        BossKind kind =
                fight.getNamespace().equals(SlopBosses.MOD_ID)
                        ? Bosses.kind(fight.getPath())
                        : null;
        int phases = kind == null ? USUAL_PHASES : kind.settings().phaseHealth().size() + 1;
        return new FightReader(fight, phases, AttackKinds::get, BossNumbers.of(fight));
    }

    // Reading

    @Override
    public ResourceLocation getFabricId() {
        return SlopBosses.id("boss_fights");
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<ResourceLocation, List<Layer>> found = new HashMap<>();
        FILES.listMatchingResourceStacks(manager)
                .forEach((file, stack) -> {
                    List<Layer> own = new ArrayList<>();
                    for (Resource resource : stack) {
                        own.add(
                                layer(
                                        file + " in " + resource.sourcePackId(),
                                        resource::openAsReader));
                    }
                    found.put(FILES.fileToId(file), own);
                });
        packs = Map.copyOf(found);
        read();
    }

    private interface Opened {
        Reader open() throws IOException;
    }

    private static Layer layer(String name, Opened file) {
        try (Reader reader = file.open()) {
            return new Layer(name, JsonParser.parseReader(reader));
        } catch (IOException | JsonParseException e) {
            return new Layer(name, null, "can't be read: " + e.getMessage());
        }
    }

    private static Path folder() {
        return FabricLoader.getInstance()
                .getConfigDir()
                .resolve(SlopBosses.MOD_ID)
                .resolve("fights");
    }

    /** Lays the owner's files over those of the packs, and reads them all. */
    private static void read() {
        Map<ResourceLocation, List<Layer>> all = new TreeMap<>();
        packs.forEach((fight, own) -> all.put(fight, new ArrayList<>(own)));
        for (Older older : OLDER) {
            JsonObject changes = older.settings().get();
            if (all.containsKey(older.fight()) && !changes.isEmpty()) {
                all.get(older.fight()).add(new Layer(older.name(), changes));
            }
        }
        List<String> wrong = new ArrayList<>();
        for (Path file : owners(wrong)) {
            String name = file.getFileName().toString();
            String shown = "config/" + SlopBosses.MOD_ID + "/fights/" + name;
            String path = name.substring(0, name.length() - ".json".length());
            ResourceLocation fight =
                    ResourceLocation.isValidPath(path) ? SlopBosses.id(path) : null;
            if (fight == null || !all.containsKey(fight)) {
                wrong.add(shown + ": there is no fight to change called " + path);
                continue;
            }
            all.get(fight).add(layer(shown, () -> Files.newBufferedReader(file)));
        }
        Map<ResourceLocation, FightRules> read = new HashMap<>();
        all.forEach((fight, own) -> {
            Stack stack = FightLayers.read(own, reader(fight));
            if (stack.rules() != null) {
                read.put(fight, stack.rules());
            }
            wrong.addAll(stack.mistakes());
        });
        layers = Map.copyOf(all);
        fights = Map.copyOf(read);
        mistakes = List.copyOf(wrong);
        mistakes.forEach(mistake ->
                SlopBosses.LOGGER.error(
                        "A boss's file is not used, because of a mistake: {}", mistake));
    }

    private static List<Path> owners(List<String> wrong) {
        Path folder = folder();
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            wrong.add(folder + " can't be read: " + e.getMessage());
            return List.of();
        }
    }

    // Telling

    private static boolean isOperator(ServerPlayer player) {
        return player.hasPermissions(Commands.LEVEL_GAMEMASTERS);
    }

    private static void tell(MinecraftServer server) {
        server.getPlayerList().getPlayers().stream()
                .filter(FightFiles::isOperator)
                .forEach(FightFiles::tell);
    }

    private static void tell(ServerPlayer player) {
        lines().forEach(player::sendSystemMessage);
    }

    /** What operators see: each file that isn't used, and why. */
    static List<Component> lines() {
        List<Component> lines = new ArrayList<>();
        for (String mistake : mistakes.subList(0, Math.min(TOLD, mistakes.size()))) {
            lines.add(
                    Component.translatableWithFallback(
                                    "commands.slop_bosses.fight_file",
                                    "Slop Bosses: this file is not used until it is right. %s",
                                    mistake)
                            .withStyle(ChatFormatting.RED));
        }
        if (mistakes.size() > TOLD) {
            lines.add(
                    Component.translatableWithFallback(
                                    "commands.slop_bosses.fight_file.more",
                                    "And %s more, in the server's log",
                                    mistakes.size() - TOLD)
                            .withStyle(ChatFormatting.RED));
        }
        return lines;
    }
}
