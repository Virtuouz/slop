package io.github.virtuouz.slop.titles.impl;

import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Either;
import io.github.virtuouz.slop.titles.api.BarInfo;
import io.github.virtuouz.slop.titles.api.Importance;
import io.github.virtuouz.slop.titles.api.TitleCard;
import io.github.virtuouz.slop.titles.impl.data.Card;
import io.github.virtuouz.slop.titles.impl.data.Names;
import io.github.virtuouz.slop.titles.impl.data.TitleFiles;
import io.github.virtuouz.slop.titles.impl.data.Trigger;
import io.github.virtuouz.slop.titles.impl.net.BarMessage;
import io.github.virtuouz.slop.titles.impl.net.ShowMessage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** The server's half: cards and triggers of data packs, places, and what is sent to players. */
public final class ServerTitles {
    private static final int LOOK_EVERY = 20;
    private static final int FADE = 10;

    private static final Set<ResourceLocation> KINDS =
            new HashSet<>(Set.of(Kinds.PLACE, Kinds.SHOWN));
    private static final Map<ServerBossEvent, BarInfo> BARS = new WeakHashMap<>();
    private static final Map<UUID, Stay<ResourceLocation>> PLACES = new HashMap<>();
    // For players without the mod: until when a title stays silent, in ticks of the server.
    private static final Map<UUID, Map<String, Long>> SILENT = new HashMap<>();

    private static Map<ResourceLocation, Card> cards = Map.of();
    private static Map<ResourceLocation, Trigger> triggers = Map.of();

    private ServerTitles() {}

    public static void start() {
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(
                        new SimpleSynchronousResourceReloadListener() {
                            @Override
                            public ResourceLocation getFabricId() {
                                return Kinds.id("server_titles");
                            }

                            @Override
                            public void onResourceManagerReload(ResourceManager resources) {
                                load(resources);
                            }
                        });
        ServerTickEvents.END_SERVER_TICK.register(ServerTitles::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            PLACES.remove(handler.player.getUUID());
            SILENT.remove(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PLACES.clear();
            SILENT.clear();
        });
    }

    public static void registerKind(ResourceLocation kind) {
        KINDS.add(kind);
    }

    private static void load(ResourceManager resources) {
        List<TitleFiles.Problem> problems = new ArrayList<>();
        BiConsumer<ResourceLocation, String> badCard =
                (id, why) -> problems.add(new TitleFiles.Problem("card", id, why));
        BiConsumer<ResourceLocation, String> badTrigger =
                (id, why) -> problems.add(new TitleFiles.Problem("trigger", id, why));
        Map<ResourceLocation, JsonElement> found = TitleFiles.read(resources, "card", badCard);
        cards = TitleFiles.parse(found, Card.CODEC, badCard);
        Map<ResourceLocation, Trigger> read =
                TitleFiles.parse(
                        TitleFiles.read(resources, "trigger", badTrigger),
                        Trigger.CODEC,
                        badTrigger);
        TitleFiles.drop(
                read,
                trigger -> TitleFiles.wrong(trigger, KINDS::contains, cards::containsKey),
                badTrigger);
        triggers = read;
        TitleFiles.log(problems);
    }

    public static Map<ResourceLocation, Card> cards() {
        return cards;
    }

    // Showing

    public static boolean installed(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, ShowMessage.TYPE);
    }

    public static void show(ServerPlayer player, TitleCard card) {
        Card shown =
                new Card(
                        Optional.of(card.name()),
                        card.line(),
                        card.style(),
                        card.importance(),
                        card.seconds(),
                        Optional.empty());
        send(player, Kinds.SHOWN, Kinds.SHOWN, Optional.empty(), shown, 0);
    }

    public static boolean show(ServerPlayer player, ResourceLocation id) {
        Card card = cards.get(id);
        if (card == null) {
            return false;
        }
        Card named = card.named(Component.literal(Names.fromId(id)));
        send(player, Kinds.SHOWN, id, Optional.empty(), named, 0);
        return true;
    }

    public static void moment(
            ServerPlayer player,
            ResourceLocation kind,
            ResourceLocation subject,
            Component name,
            Predicate<ResourceLocation> hasTag) {
        Trigger.select(triggers, kind, subject, hasTag)
                .map(Map.Entry::getValue)
                .ifPresent(trigger ->
                        send(
                                player,
                                kind,
                                subject,
                                trigger.first().map(card -> card(card).named(name)),
                                card(trigger.card()).named(name),
                                trigger.againAfterSeconds()));
    }

    private static Card card(Either<ResourceLocation, Card> card) {
        return card.map(cards::get, inline -> inline);
    }

    private static void send(
            ServerPlayer player,
            ResourceLocation kind,
            ResourceLocation subject,
            Optional<Card> first,
            Card card,
            double again) {
        if (installed(player)) {
            ServerPlayNetworking.send(player, new ShowMessage(kind, subject, first, card, again));
            return;
        }
        long now = player.server.getTickCount();
        Map<String, Long> silent = SILENT.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        String key = kind + " " + subject;
        boolean known = silent.containsKey(key);
        if (silent.getOrDefault(key, Long.MIN_VALUE) > now) {
            return;
        }
        if (again > 0) {
            silent.put(key, now + Math.round(again * 20));
        }
        vanilla(player, known ? card : first.orElse(card));
    }

    /** The game's own titles. Everyday things only get the line above the hotbar. */
    private static void vanilla(ServerPlayer player, Card whole) {
        Card card = whole.split();
        Component name = card.name().orElse(Component.empty());
        if (card.importance() < Importance.NOTABLE) {
            player.displayClientMessage(name, true);
            return;
        }
        int stay = (int) Math.round(card.seconds().orElse(3.5) * 20) - 2 * FADE;
        player.connection.send(
                new ClientboundSetTitlesAnimationPacket(FADE, Math.max(stay, FADE), FADE));
        player.connection.send(
                new ClientboundSetSubtitleTextPacket(card.line().orElse(Component.empty())));
        player.connection.send(new ClientboundSetTitleTextPacket(name));
    }

    // Places

    private static void tick(MinecraftServer server) {
        if (triggers.isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if ((server.getTickCount() + player.getId()) % LOOK_EVERY == 0) {
                look(player, server.getTickCount());
            }
        }
    }

    private static void look(ServerPlayer player, long now) {
        Registry<Structure> all = player.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ResourceLocation here = placeAt(player, all);
        Predicate<ResourceLocation> hasTag = here == null ? tag -> false : tagsOf(all, here);
        long needed =
                here == null
                        ? 0
                        : Trigger.select(triggers, Kinds.PLACE, here, hasTag)
                                .map(found -> Math.round(found.getValue().staySeconds() * 20))
                                .orElse(0L);
        if (PLACES.computeIfAbsent(player.getUUID(), id -> new Stay<>())
                .update(here, now, needed)) {
            moment(player, Kinds.PLACE, here, Names.of("structure", here), hasTag);
        }
    }

    /** The structure that the player stands in a piece of, if any trigger is about it. */
    private static ResourceLocation placeAt(ServerPlayer player, Registry<Structure> all) {
        var structures = player.serverLevel().structureManager();
        var at = player.blockPosition();
        if (!player.serverLevel().isLoaded(at) || !structures.hasAnyStructureAt(at)) {
            return null;
        }
        for (Structure structure : structures.getAllStructuresAt(at).keySet()) {
            ResourceLocation id = all.getKey(structure);
            if (id != null
                    && Trigger.select(triggers, Kinds.PLACE, id, tagsOf(all, id)).isPresent()) {
                StructureStart start = structures.getStructureWithPieceAt(at, structure);
                if (start.isValid()) {
                    return id;
                }
            }
        }
        return null;
    }

    private static Predicate<ResourceLocation> tagsOf(
            Registry<Structure> all, ResourceLocation id) {
        return tag ->
                all.getHolder(id)
                        .filter(holder -> holder.is(TagKey.create(Registries.STRUCTURE, tag)))
                        .isPresent();
    }

    // Boss bars

    public static void describe(ServerBossEvent bar, BarInfo info) {
        if (!info.equals(BARS.put(bar, info))) {
            bar.getPlayers().forEach(player -> tell(player, bar, info));
        }
    }

    /** Someone is about to get this bar. */
    public static void joins(ServerBossEvent bar, ServerPlayer player) {
        BarInfo info = BARS.get(bar);
        if (info != null) {
            tell(player, bar, info);
        }
    }

    private static void tell(ServerPlayer player, ServerBossEvent bar, BarInfo info) {
        if (ServerPlayNetworking.canSend(player, BarMessage.TYPE)) {
            ServerPlayNetworking.send(player, new BarMessage(bar.getId(), info));
        }
    }
}
