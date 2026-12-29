package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Which trims each player wears, and how far each pattern is. The pieces are looked at when they
 * change and the materials' conditions once a second, so a player without trims costs nothing.
 */
public final class WornTrims {
    /** The event that a material's condition is asked with. */
    static final ResourceLocation EVENT = SlopArmor.id("trim");

    private static final int SECOND = 20;
    private static final double SPARKS_REST = 10;
    private static final ResourceLocation SPARKS = SlopArmor.id("sparks");
    static final Perf.Part PERF = Perf.part(SlopArmor.MOD_ID, "trims");

    private static final Map<UUID, State> STATES = new HashMap<>();
    // What each player's game was told last. Outlives the state, to take back what it said.
    private static final Map<UUID, TrimsMessage> SENT = new HashMap<>();

    // In a player's game: what the server said about its own player.
    private static volatile List<Worn> own = List.of();

    private WornTrims() {}

    /** One pattern on the pieces, before asking what of it acts. */
    private static final class Pattern {
        private final PatternData data;
        private final Set<ResourceLocation> materials = new LinkedHashSet<>();
        private int pieces;

        private Pattern(PatternData data) {
            this.data = data;
        }
    }

    private static final class State {
        private final ServerPlayer player;
        private Map<ResourceLocation, Pattern> patterns = Map.of();
        private List<Worn> worn = List.of();
        private List<GearPiece> effects = List.of();
        // When each material's condition last held, by pattern.
        private final Map<ResourceLocation, Map<ResourceLocation, Integer>> held = new HashMap<>();

        private State(ServerPlayer player) {
            this.player = player;
        }
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(TrimsMessage.TYPE, TrimsMessage.CODEC);
        // Also called for everything somebody wears as they join.
        ServerEntityEvents.EQUIPMENT_CHANGE.register((entity, slot, before, now) -> {
            if (entity instanceof ServerPlayer player && TrimData.SLOTS.contains(slot)) {
                look(player);
            }
        });
        // The new entity starts without armor, and without a change if it gets none.
        ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) -> look(player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.player));
        ServerTickEvents.END_SERVER_TICK.register(PERF.server(WornTrims::tick));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STATES.clear();
            SENT.clear();
            Marks.clear();
            Magnet.clear();
        });
    }

    /** What acts for this player; for others than its own a player's game knows nothing. */
    public static List<Worn> of(Player player) {
        if (Downed.is(player)) {
            return List.of();
        }
        if (player instanceof ServerPlayer server) {
            State state = STATES.get(server.getUUID());
            return state == null || state.player != server ? List.of() : state.worn;
        }
        return player.isLocalPlayer() ? own : List.of();
    }

    /** Only asked on a hit, a kill or in water. Mobs need no player state or messages. */
    public static List<Worn> of(LivingEntity wearer) {
        if (wearer instanceof Player player) {
            return of(player);
        }
        if (!(wearer instanceof Mob mob) || mob.level().isClientSide || !Occupations.active(mob)) {
            return List.of();
        }
        var settings = ArmorConfig.file().get().trims();
        List<Worn> worn = new ArrayList<>();
        patterns(mob)
                .forEach((id, pattern) -> {
                    if (settings.allows(id)) {
                        var helping =
                                pattern.materials.stream()
                                        .filter(material ->
                                                TrimData.material(mob.registryAccess(), material)
                                                        .filter(data ->
                                                                TrimConditions.holds(
                                                                        data.when(),
                                                                        mob,
                                                                        pattern.pieces))
                                                        .isPresent())
                                        .toList();
                        worn.add(worn(id, pattern, helping));
                    }
                });
        return worn;
    }

    private static Worn worn(ResourceLocation id, Pattern pattern, List<ResourceLocation> helping) {
        int step = Math.min(TrimRule.STEPS, pattern.pieces + (helping.isEmpty() ? 0 : 1));
        return new Worn(id, pattern.data, pattern.pieces, step, helping);
    }

    /** The trims as a piece of gear, for those that are effects. */
    public static List<GearPiece> gear(Player player) {
        if (Downed.is(player)) {
            return List.of();
        }
        if (player instanceof ServerPlayer server) {
            State state = STATES.get(server.getUUID());
            return state == null || state.player != server ? List.of() : state.effects;
        }
        return List.of();
    }

    /** In a player's game: the server's message, or null when it is left. */
    public static void receive(TrimsMessage message, HolderLookup.Provider registries) {
        if (message == null) {
            own = List.of();
            return;
        }
        List<Worn> worn = new ArrayList<>();
        for (TrimsMessage.Entry entry : message.trims()) {
            TrimData.pattern(registries, entry.pattern())
                    .filter(data -> entry.step() >= 1 && entry.step() <= TrimRule.STEPS)
                    .ifPresent(data ->
                            worn.add(
                                    new Worn(
                                            entry.pattern(),
                                            data,
                                            entry.pieces(),
                                            entry.step(),
                                            entry.helping())));
        }
        own = List.copyOf(worn);
    }

    /** Looks at the pieces a player wears. */
    private static void look(ServerPlayer player) {
        PERF.enter();
        try {
            Map<ResourceLocation, Pattern> patterns = patterns(player);
            State state = STATES.get(player.getUUID());
            if (state == null || state.player != player) {
                if (patterns.isEmpty()) {
                    STATES.remove(player.getUUID());
                    send(player, TrimsMessage.NONE);
                    return;
                }
                state = new State(player);
                STATES.put(player.getUUID(), state);
            }
            state.patterns = patterns;
            state.held.keySet().retainAll(patterns.keySet());
            judge(state);
            if (patterns.isEmpty()) {
                STATES.remove(player.getUUID());
                // Nobody asks for this player each tick any more, so what runs has to end now.
                move(player);
            }
        } finally {
            PERF.exit();
        }
    }

    private static Map<ResourceLocation, Pattern> patterns(LivingEntity player) {
        Map<ResourceLocation, Pattern> patterns = new LinkedHashMap<>();
        for (EquipmentSlot slot : TrimData.SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) {
                continue;
            }
            Optional<ResourceLocation> id = TrimData.id(trim.pattern());
            Optional<PatternData> data =
                    id.flatMap(name -> TrimData.pattern(player.registryAccess(), name));
            if (data.isPresent()) {
                Pattern pattern =
                        patterns.computeIfAbsent(id.get(), key -> new Pattern(data.get()));
                pattern.pieces++;
                TrimData.id(trim.material()).ifPresent(pattern.materials::add);
            }
        }
        for (Pattern pattern : patterns.values()) {
            pattern.data
                    .rule()
                    .ifPresent(rule ->
                            pattern.pieces =
                                    Math.clamp(
                                            rule.pieces(pattern.pieces, player.getArmorSlots()),
                                            pattern.pieces,
                                            4));
        }
        return patterns;
    }

    /** Works out what acts now, by the settings and the materials' conditions. */
    private static void judge(State state) {
        ArmorConfig.Trims settings = ArmorConfig.file().get().trims();
        List<Worn> worn = new ArrayList<>();
        ResourceLocation began = null;
        for (var entry : state.patterns.entrySet()) {
            if (!settings.allows(entry.getKey())) {
                continue;
            }
            Pattern pattern = entry.getValue();
            List<ResourceLocation> helping =
                    pattern.materials.stream()
                            .filter(material -> helps(state, entry.getKey(), pattern, material))
                            .toList();
            if (!helping.isEmpty() && !helped(state, entry.getKey())) {
                began = helping.getFirst();
            }
            worn.add(worn(entry.getKey(), pattern, helping));
        }
        if (worn.equals(state.worn)) {
            return;
        }
        state.worn = List.copyOf(worn);
        state.effects = effects(worn);
        send(state.player, TrimsMessage.of(worn));
        if (began != null) {
            sparks(state.player, began);
        }
    }

    private static boolean helped(State state, ResourceLocation pattern) {
        return state.worn.stream()
                .anyMatch(worn -> worn.pattern().equals(pattern) && !worn.helping().isEmpty());
    }

    private static boolean helps(
            State state, ResourceLocation id, Pattern pattern, ResourceLocation material) {
        MaterialData data = TrimData.material(state.player.registryAccess(), material).orElse(null);
        if (data == null) {
            return false;
        }
        int now = state.player.server.getTickCount();
        Map<ResourceLocation, Integer> held =
                state.held.computeIfAbsent(id, key -> new HashMap<>());
        // The condition sees the pattern as the effect, and the number of its pieces as strength.
        if (data.when()
                .test(
                        new EffectContext(
                                state.player, Optional.empty(), id, EVENT, pattern.pieces, 0))) {
            held.put(material, now);
            return true;
        }
        Integer last = held.get(material);
        return last != null && now - last < data.lingers() * SECOND;
    }

    private static void sparks(ServerPlayer player, ResourceLocation material) {
        if (Marks.within(player, SPARKS, SPARKS_REST)) {
            return;
        }
        Marks.set(player, SPARKS);
        TextColor color =
                player.registryAccess()
                        .registryOrThrow(Registries.TRIM_MATERIAL)
                        .getHolder(ResourceKey.create(Registries.TRIM_MATERIAL, material))
                        .map(holder -> holder.value().description().getStyle().getColor())
                        .orElse(null);
        int rgb = color == null ? 0xFFFFFF : color.getValue();
        Effects.cloud(
                player.serverLevel(),
                new DustParticleOptions(
                        new Vector3f(
                                (rgb >> 16 & 255) / 255F,
                                (rgb >> 8 & 255) / 255F,
                                (rgb & 255) / 255F),
                        0.7F),
                player.position().add(0, player.getBbHeight() * 0.6, 0),
                8,
                new Vec3(0.3, 0.45, 0.3),
                0);
    }

    private static List<GearPiece> effects(List<Worn> worn) {
        List<GearPiece> pieces = new ArrayList<>();
        for (Worn each : worn) {
            each.data().effect().ifPresent(effect -> pieces.add(Acting.of(each, effect)));
        }
        return List.copyOf(pieces);
    }

    /** A trim that is an effect, as a piece of gear that isn't an item. */
    private record Acting(GearSlot slot, List<GearEffect> effects) implements GearPiece {
        private static Acting of(Worn worn, EffectData effect) {
            // Whatever slots the file names: a trim is on all of them together.
            GearSlot slot = effect.slots().getFirst();
            return new Acting(
                    slot,
                    List.of(
                            new GearEffect(
                                    worn.pattern().withPrefix("trim/"),
                                    Optional.of(effect),
                                    worn.data().strength().get(worn.step() - 1),
                                    GearEffect.unable(effect, slot, CombatSignals.isActive()))));
        }

        @Override
        public ItemStack stack() {
            return ItemStack.EMPTY;
        }
    }

    private static void send(ServerPlayer player, TrimsMessage message) {
        TrimsMessage before = SENT.getOrDefault(player.getUUID(), TrimsMessage.NONE);
        if (message.equals(before) || !ServerPlayNetworking.canSend(player, TrimsMessage.TYPE)) {
            return;
        }
        SENT.put(player.getUUID(), message);
        ServerPlayNetworking.send(player, message);
    }

    private static void tick(MinecraftServer server) {
        if (STATES.isEmpty()) {
            return;
        }
        int now = server.getTickCount();
        // A copy: what a condition of another mod does may make a player leave.
        for (State state : List.copyOf(STATES.values())) {
            ServerPlayer player = state.player;
            int turn = Math.floorMod(now + player.getId(), SECOND);
            if (turn == 0) {
                if (server.getPlayerList().getPlayer(player.getUUID()) != player) {
                    forget(player);
                    continue;
                }
                judge(state);
            }
            Magnet.tick(player, turn);
            Wayfinder.tick(player, now);
            move(player);
        }
    }

    private static void move(ServerPlayer player) {
        Leap.tick(player);
        WallPass.tick(player);
        WingBeat.tick(player);
        LongRun.tick(player);
        TreeFelling.tick(player);
        OreSense.tick(player);
        FieldHarvest.tick(player);
        ThirdHand.tick(player);
    }

    private static void forget(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state != null && state.player == player) {
            STATES.remove(player.getUUID());
        }
        SENT.remove(player.getUUID());
        Magnet.forget(player);
    }
}
