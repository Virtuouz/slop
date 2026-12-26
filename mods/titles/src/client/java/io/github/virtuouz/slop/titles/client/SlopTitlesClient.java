package io.github.virtuouz.slop.titles.client;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import io.github.virtuouz.slop.titles.client.draw.Bars;
import io.github.virtuouz.slop.titles.impl.Kinds;
import io.github.virtuouz.slop.titles.impl.data.Card;
import io.github.virtuouz.slop.titles.impl.data.Names;
import io.github.virtuouz.slop.titles.impl.net.BarMessage;
import io.github.virtuouz.slop.titles.impl.net.ShowMessage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

public final class SlopTitlesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Cards.loadSettings();
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(
                        new SimpleSynchronousResourceReloadListener() {
                            @Override
                            public ResourceLocation getFabricId() {
                                return Kinds.id("titles");
                            }

                            @Override
                            public void onResourceManagerReload(ResourceManager resources) {
                                Library.load(resources);
                                // F3 and T also takes over changed settings.
                                Cards.loadSettings();
                            }
                        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level != null && !client.isPaused()) {
                Cards.tick(client);
                Watcher.tick(client);
                Bars.tick();
            }
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            Cards.joined(client);
            Watcher.reset();
            Bars.reset();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Cards.left());
        ClientPlayNetworking.registerGlobalReceiver(
                ShowMessage.TYPE,
                (message, context) ->
                        Cards.moment(
                                message.kind(),
                                message.subject(),
                                message.first(),
                                message.card(),
                                message.againAfterSeconds()));
        ClientPlayNetworking.registerGlobalReceiver(
                BarMessage.TYPE, (message, context) -> Bars.told(message.id(), message.info()));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) ->
                dispatcher.register(
                        literal("slop_titles_client")
                                .then(
                                        literal("show")
                                                .then(
                                                        argument(
                                                                        "card",
                                                                        ResourceLocationArgument
                                                                                .id())
                                                                .suggests((context, builder) ->
                                                                        SharedSuggestionProvider
                                                                                .suggestResource(
                                                                                        Library
                                                                                                .cards()
                                                                                                .keySet(),
                                                                                        builder))
                                                                .executes(context ->
                                                                        show(
                                                                                context.getSource(),
                                                                                context.getArgument(
                                                                                        "card",
                                                                                        ResourceLocation
                                                                                                .class)))))
                                .then(
                                        literal("check")
                                                .executes(context -> check(context.getSource())))
                                .then(
                                        literal("forget")
                                                .executes(
                                                        context -> forget(context.getSource())))));
    }

    private static int show(FabricClientCommandSource source, ResourceLocation id) {
        Card card = Library.cards().get(id);
        if (card == null) {
            source.sendError(Component.translatable("commands.slop_titles.no_card", id.toString()));
            return 0;
        }
        Card named = card.named(Component.literal(Names.fromId(id)));
        return Cards.offer(Kinds.SHOWN, Kinds.SHOWN, named, 0) ? 1 : 0;
    }

    private static int check(FabricClientCommandSource source) {
        var problems = Library.problems();
        if (problems.isEmpty()) {
            source.sendFeedback(Component.translatable("commands.slop_titles.fine"));
        }
        problems.forEach(problem -> source.sendError(Component.literal(problem.toString())));
        return problems.size();
    }

    private static int forget(FabricClientCommandSource source) {
        Cards.forget();
        source.sendFeedback(Component.translatable("commands.slop_titles.forgotten"));
        return 1;
    }
}
