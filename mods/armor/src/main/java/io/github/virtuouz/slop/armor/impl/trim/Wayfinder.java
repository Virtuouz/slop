package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.core.api.jobs.Wanted;
import io.github.virtuouz.slop.core.api.world.StructureSearch;
import io.github.virtuouz.slop.core.api.world.StructureSearch.Place;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.apache.commons.lang3.StringUtils;

/**
 * The wearer's compass points to the nearest structure they haven't been to.
 *
 * @param blocks how far away it finds one
 * @param namedFrom from which step it says what it is
 */
public record Wayfinder(List<Double> blocks, int namedFrom) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("find_places");
    static final MapCodec<Wayfinder> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("blocks", 1, 10000)
                                            .fieldOf("blocks")
                                            .forGetter(Wayfinder::blocks),
                                    Codec.intRange(1, STEPS + 1)
                                            .optionalFieldOf("named_from", 4)
                                            .forGetter(Wayfinder::namedFrom))
                            .apply(i, Wayfinder::new));

    private static final TagKey<Structure> SKIPS =
            TagKey.create(Registries.STRUCTURE, SlopArmor.id("wayfinder_skips"));

    private static final int SECOND = 20;
    private static final int LOOK = 2 * SECOND;
    // After a search that broke off, the next one waits.
    private static final int WAIT = 30 * SECOND;
    // How far to go until it is worth looking again where nothing was, squared.
    private static final double GONE = 500 * 500;
    // A target counts until it is so many times further away than a search reaches.
    private static final double LEFT = 1.25;
    // From here on the place itself should be there. If it isn't, it never was. Squared.
    private static final double ARRIVED = 48 * 48;

    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    private static final class State {
        private ResourceKey<Level> dimension;
        private double reach;
        private boolean searching;
        private Place place;
        // Where the needle points, which is better known once the place is loaded.
        private BlockPos at;
        private BlockPos nothingFrom;
        private int waits;
        private boolean held;
        private boolean below;
        private TargetMessage sent = TargetMessage.NOWHERE;
    }

    static void register() {
        TrimRules.register(ID, CODEC);
        SeenPlaces.register();
        PayloadTypeRegistry.playS2C().register(TargetMessage.TYPE, TargetMessage.CODEC);
        // Everybody, with the trim or without it.
        ServerTickEvents.END_SERVER_TICK.register(WornTrims.PERF.server(Wayfinder::look));
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        MutableComponent text = RuleText.line(ID, value(step)).copy();
        return step >= namedFrom
                ? text.append(Component.translatable("rule.slop_armor.find_places.named"))
                : text;
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.number(blocks, step));
    }

    private static void look(MinecraftServer server) {
        if (!ArmorConfig.file().get().trims().enabled()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isSpectator()
                    && Math.floorMod(server.getTickCount() + player.getId(), LOOK) == 0) {
                SeenPlaces.look(player);
            }
        }
    }

    static void tick(ServerPlayer player, int now) {
        // One tick after it was noted where they are.
        if (Math.floorMod(now + player.getId(), LOOK) != 1) {
            return;
        }
        var rule = Trims.rule(player, Wayfinder.class).orElse(null);
        if (rule == null || !player.isAlive() || !carriesCompass(player)) {
            // The place is kept: whoever takes the compass out again goes on.
            State state = STATES.get(player);
            if (state != null) {
                state.held = false;
            }
            return;
        }
        State state = STATES.computeIfAbsent(player, key -> new State());
        double reach = rule.rule().blocks.get(rule.step() - 1);
        boolean named = rule.step() >= rule.rule().namedFrom;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != state.dimension || reach > state.reach) {
            // More is in reach. What was found already is still the nearest.
            state.nothingFrom = null;
            if (level.dimension() != state.dimension) {
                state.place = null;
                state.searching = false;
            }
        }
        state.dimension = level.dimension();
        state.reach = reach;
        if (state.place != null) {
            arrive(player, level, state);
        }
        if (state.place != null
                && (distance(player, state.at) > Mth.square(reach * LEFT)
                        || SeenPlaces.of(player, level.dimension())
                                .contains(state.place.chunk().toLong()))) {
            state.place = null;
        }
        if (state.nothingFrom != null && distance(player, state.nothingFrom) > GONE) {
            state.nothingFrom = null;
        }
        if (state.place == null
                && state.nothingFrom == null
                && !state.searching
                && now >= state.waits) {
            search(player, level, state, named);
        }
        boolean holds = isCompass(player.getMainHandItem()) || isCompass(player.getOffhandItem());
        if (holds && !state.held && !state.searching) {
            say(player, state, named);
        }
        state.held = holds;
        send(player, state);
    }

    private static void search(ServerPlayer player, ServerLevel level, State state, boolean named) {
        BlockPos from = player.blockPosition();
        ResourceKey<Level> dimension = level.dimension();
        state.searching = true;
        boolean began =
                StructureSearch.near(level, from, (int) state.reach)
                        .only(structure -> !structure.is(SKIPS))
                        .except(SeenPlaces.of(player, dimension))
                        .start(
                                SlopArmor.MOD_ID,
                                player.getUUID(),
                                Wanted.online(player),
                                found -> {
                                    if (state.dimension == dimension) {
                                        found(player, state, from, found, named);
                                    }
                                },
                                () -> later(player, state));
        if (!began) {
            later(player, state);
        }
    }

    private static void later(ServerPlayer player, State state) {
        state.searching = false;
        state.waits = player.server.getTickCount() + WAIT;
    }

    private static void found(
            ServerPlayer player, State state, BlockPos from, Optional<Place> found, boolean named) {
        state.searching = false;
        state.below = false;
        state.place = found.orElse(null);
        state.at = found.map(Place::pos).orElse(null);
        state.nothingFrom = found.isPresent() ? null : from;
        if (state.held) {
            say(player, state, named);
        }
        send(player, state);
    }

    /** Close to the place it is known better, and may turn out not to be there. */
    private static void arrive(ServerPlayer player, ServerLevel level, State state) {
        var chunk = SeenPlaces.chunk(level, state.place.chunk());
        if (chunk == null) {
            return;
        }
        Structure structure =
                level.registryAccess()
                        .registryOrThrow(Registries.STRUCTURE)
                        .get(state.place.structure());
        StructureStart start =
                structure == null ? null : SeenPlaces.start(level, structure, state.place.chunk());
        if (start == null) {
            if (distance(player, state.at) < ARRIVED) {
                SeenPlaces.add(player, level.dimension(), state.place.chunk());
            }
            return;
        }
        BoundingBox box = start.getBoundingBox();
        state.at = box.getCenter();
        BlockPos feet = player.blockPosition();
        // Nothing to be seen, though the needle turns round and round.
        if (!state.below
                && feet.getX() >= box.minX()
                && feet.getX() <= box.maxX()
                && feet.getZ() >= box.minZ()
                && feet.getZ() <= box.maxZ()
                && (feet.getY() < box.minY() || feet.getY() > box.maxY())) {
            state.below = true;
            tell(player, feet.getY() > box.maxY() ? "below" : "above");
        }
    }

    private static double distance(ServerPlayer player, BlockPos to) {
        return Mth.square(player.getX() - to.getX()) + Mth.square(player.getZ() - to.getZ());
    }

    private static boolean carriesCompass(ServerPlayer player) {
        return player.getInventory().contains(Wayfinder::isCompass);
    }

    /** One that would point to the world's spawn, not one bound to a lodestone. */
    public static boolean isCompass(ItemStack stack) {
        return stack.is(Items.COMPASS) && !stack.has(DataComponents.LODESTONE_TRACKER);
    }

    // What the player hears of it

    private static void say(ServerPlayer player, State state, boolean named) {
        if (state.place == null) {
            if (state.nothingFrom != null) {
                tell(player, "nothing", RuleText.number(state.reach));
            }
            return;
        }
        double blocks = Math.sqrt(distance(player, state.at));
        // Not to the block: it is a needle.
        long about = Math.max(50, Math.round(blocks / 50) * 50);
        if (named) {
            tell(player, "named", name(state.place.structure().location()), about);
        } else {
            tell(player, "found", about);
        }
    }

    /** The game has no names for structures. Without one of ours or a pack's, the ID has to do. */
    private static Component name(ResourceLocation structure) {
        String path = structure.getPath();
        return Component.translatableWithFallback(
                structure.toLanguageKey("structure"),
                StringUtils.capitalize(
                        path.substring(path.lastIndexOf('/') + 1).replace('_', ' ')));
    }

    private static void tell(ServerPlayer player, String what, Object... values) {
        player.displayClientMessage(
                Component.translatable("trim.slop_armor.find_places." + what, values)
                        .withStyle(ChatFormatting.GRAY),
                true);
    }

    private static void send(ServerPlayer player, State state) {
        TargetMessage message =
                state.place == null
                        ? TargetMessage.NOWHERE
                        : new TargetMessage(Optional.of(GlobalPos.of(state.dimension, state.at)));
        if (!message.equals(state.sent)
                && ServerPlayNetworking.canSend(player, TargetMessage.TYPE)) {
            state.sent = message;
            ServerPlayNetworking.send(player, message);
        }
    }

    /** Where the player's compass points just now, for tests. */
    public static Optional<Place> target(ServerPlayer player) {
        State state = STATES.get(player);
        return state == null ? Optional.empty() : Optional.ofNullable(state.place);
    }
}
