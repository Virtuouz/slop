package io.github.virtuouz.slop.testbed.stress;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.Sweep;
import io.github.virtuouz.slop.combat.impl.move.CombatTrace;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.core.impl.perf.PerfCommand;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import io.github.virtuouz.slop.core.impl.perf.Snapshot;
import io.github.virtuouz.slop.core.impl.perf.Table;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The stress test: with the system property {@code slop.stress} a dedicated server fills itself
 * with mobs, bosses and simulated players, measures, writes a table and stops. {@code ./gradlew
 * :testbed:stressServer} runs it. Without the property this does nothing at all.
 *
 * <p>It runs in phases: players alone; then 100 special mobs, two netherite bosses, a boss with
 * followers, a force field and an arena reset that never ends, with 10 and then 30 players; then
 * players flying into new land; then searches as {@code /locate} makes them.
 */
public final class Stress implements ModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("slop_stress");

    /** The floor the fight is on, above all land. */
    private static final int FLOOR = 199;

    private static final Vec3 MIDDLE = new Vec3(0.5, FLOOR + 1, 0.5);
    private static final int ARENA = 32;
    // The arena that is cleared again and again, beside the fight.
    private static final int RESET_Z = 160;
    private static final int RESET_RADIUS = 48;
    private static final int RESET_LAYERS = 4;
    private static final int FILL_PER_TICK = 2000;
    private static final int SPECIAL_MOBS = 100;
    private static final double FLIGHT = 1;

    private static final List<EntityType<? extends Mob>> TYPES =
            List.of(
                    EntityType.ZOMBIE,
                    EntityType.HUSK,
                    EntityType.SKELETON,
                    EntityType.STRAY,
                    EntityType.CREEPER,
                    EntityType.SPIDER,
                    EntityType.WITCH,
                    EntityType.VINDICATOR,
                    EntityType.PILLAGER,
                    EntityType.BLAZE,
                    EntityType.EVOKER);

    private static final Perf.Part SETUP = Perf.part("harness", "the test's own work");

    private final Random random = new Random(216);
    private final List<FakeClient> players = new ArrayList<>();
    private final List<Mob> mobs = new ArrayList<>();
    private final List<Mob> bosses = new ArrayList<>();
    private final Table table = new Table();
    private final List<String> notes = new ArrayList<>();
    private final Search search = new Search();
    private final Nearest nearest = new Nearest();
    private final double scale = Double.parseDouble(System.getProperty("slop.stress.scale", "1"));

    private MinecraftServer server;
    private int phase;
    private int tick;
    private int filling = -1;
    private int resets;
    private long compressedBefore;
    private boolean fighting;

    /** A stretch of the run: ticks to settle, then ticks to measure. */
    private record Phase(String name, int players, int settle, int measure) {}

    private static final List<Phase> PHASES =
            List.of(
                    new Phase("players alone", 10, 200, 300),
                    new Phase("fight, 10 players", 10, 300, 900),
                    new Phase("fight, 30 players", 30, 200, 900),
                    new Phase("travel, 30 players", 30, 40, 700));

    @Override
    public void onInitialize() {
        if (System.getProperty("slop.stress") == null) {
            return;
        }
        ResourceManagerHelper.registerBuiltinResourcePack(
                ResourceLocation.fromNamespaceAndPath("slop_testbed", "stress"),
                FabricLoader.getInstance().getModContainer("slop_testbed").orElseThrow(),
                ResourcePackActivationType.ALWAYS_ENABLED);
        // After the core has noted when the tick began, so that this work is part of it.
        ResourceLocation late = ResourceLocation.fromNamespaceAndPath("slop_testbed", "stress");
        ServerTickEvents.START_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, late);
        ServerTickEvents.START_SERVER_TICK.register(late, this::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(this::start);
        search.register();
        ArenaReset.onFinished((level, report) -> resets++);
    }

    private void start(MinecraftServer started) {
        server = started;
        ServerLevel level = server.overworld();
        server.setDifficulty(Difficulty.NORMAL, true);
        GameRules rules = level.getGameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        rules.getRule(GameRules.RULE_MOBGRIEFING).set(false, server);
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        rules.getRule(GameRules.RULE_DOMOBLOOT).set(false, server);
        rules.getRule(GameRules.RULE_DOENTITYDROPS).set(false, server);
        rules.getRule(GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(true, server);
        rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, server);
        level.setDayTime(18000);
        for (int x = (-RESET_RADIUS) >> 4; x <= RESET_RADIUS >> 4; x++) {
            for (int z = (RESET_Z - RESET_RADIUS) >> 4; z <= (RESET_Z + RESET_RADIUS) >> 4; z++) {
                level.setChunkForced(x, z, true);
                floor(level, x, z);
            }
        }
        for (int x = -ARENA; x <= ARENA; x++) {
            for (int z = -ARENA; z <= ARENA; z++) {
                boolean wall = Math.abs(x) == ARENA || Math.abs(z) == ARENA;
                for (int y = FLOOR; y <= FLOOR + (wall ? 3 : 0); y++) {
                    set(level, new BlockPos(x, y, z), Blocks.SMOOTH_STONE);
                }
            }
        }
        for (int x = -3; x <= 2; x++) {
            for (int z = -3; z <= 2; z++) {
                level.setChunkForced(x, z, true);
            }
        }
        notes.add("Slop stress test, " + LocalDateTime.now().withNano(0));
        notes.add(
                "processors "
                        + Runtime.getRuntime().availableProcessors()
                        + ", load at start "
                        + load()
                        + ", Java "
                        + System.getProperty("java.version")
                        + ", heap "
                        + Runtime.getRuntime().maxMemory() / (1 << 20)
                        + " MB");
        notes.add(
                "mods "
                        + String.join(
                                ", ",
                                FabricLoader.getInstance().getAllMods().stream()
                                        .map(mod -> mod.getMetadata().getId())
                                        .filter(id ->
                                                !id.startsWith("fabric") && !id.endsWith("_test"))
                                        .filter(id ->
                                                !id.startsWith("com_") && !id.startsWith("org_"))
                                        .filter(id -> !id.equals("java") && !id.equals("minecraft"))
                                        .sorted()
                                        .toList()));
        LOG.info("Stress test started");
    }

    private static String load() {
        return String.format(
                Locale.ROOT,
                "%.1f",
                ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage());
    }

    private static void floor(ServerLevel level, int chunkX, int chunkZ) {
        for (int x = chunkX << 4; x < (chunkX << 4) + 16; x++) {
            for (int z = chunkZ << 4; z < (chunkZ << 4) + 16; z++) {
                set(level, new BlockPos(x, FLOOR - 1, z), Blocks.SMOOTH_STONE);
            }
        }
    }

    private static void set(ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private void tick(MinecraftServer ticking) {
        if (server == null || phase > PHASES.size()) {
            return;
        }
        try {
            SETUP.enter();
            try {
                step();
            } finally {
                SETUP.exit();
            }
        } catch (RuntimeException e) {
            LOG.error("The stress test failed", e);
            phase = Integer.MAX_VALUE;
            server.halt(false);
        }
    }

    private void step() {
        if (phase == PHASES.size()) {
            // Over many ticks, and before /locate makes the chunks that are searched.
            if (!nearest.step(server.overworld(), table)
                    || !search.beside(server.overworld(), table)) {
                return;
            }
            finish();
            return;
        }
        Phase now = PHASES.get(phase);
        int settle = scaled(now.settle);
        int measure = scaled(now.measure);
        if (tick == 0) {
            begin(now);
        }
        if (tick == settle) {
            compressedBefore = FakeClient.COMPRESSED.sum();
            FakeClient.KINDS.clear();
            players.forEach(player -> {
                player.swings = 0;
                player.hits = 0;
            });
            resets = 0;
            Recorder.start(server);
        }
        play(now);
        if (tick == settle + measure) {
            end(now);
            phase++;
            tick = 0;
        } else {
            tick++;
        }
    }

    private int scaled(int ticks) {
        return Math.max(20, (int) (ticks * scale));
    }

    private void begin(Phase now) {
        LOG.info("Phase: {}", now.name);
        while (players.size() < now.players) {
            join(players.size());
        }
        if (now.name.startsWith("fight") && !fighting) {
            fighting = true;
            spawnAll();
        }
        if (now.name.startsWith("travel")) {
            search.start(server.overworld());
        }
    }

    private void join(int index) {
        double angle = index * 2.4;
        Vec3 at = MIDDLE.add(Math.cos(angle) * 20, 0, Math.sin(angle) * 20);
        FakeClient client = new FakeClient(server, index, at);
        players.add(client);
        var player = client.player;
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, -1, 3));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        // A weapon with effects, as the mod rolls them.
        server.getCommands()
                .performPrefixedCommand(
                        player.createCommandSourceStack().withPermission(4).withSuppressedOutput(),
                        "slopweapons give boss");
    }

    private void spawnAll() {
        ServerLevel level = server.overworld();
        topUp(level);
        bosses.add(miniboss(level, EntityType.ZOMBIE, new Vec3(12, 0, 0)));
        bosses.add(miniboss(level, EntityType.SKELETON, new Vec3(-12, 0, 0)));
        // A boss of Slop Bosses that has followers and calls creatures.
        EntityType<?> type =
                BuiltInRegistries.ENTITY_TYPE.get(
                        ResourceLocation.fromNamespaceAndPath("slop_bosses", "placeholder"));
        Mob boss = (Mob) type.create(level);
        boss.moveTo(MIDDLE.add(0, 0, 14));
        boss.finalizeSpawn(
                level,
                level.getCurrentDifficultyAt(boss.blockPosition()),
                MobSpawnType.COMMAND,
                null);
        level.addFreshEntity(boss);
        bosses.add(boss);
    }

    private Mob miniboss(ServerLevel level, EntityType<? extends Mob> type, Vec3 offset) {
        Mob boss = type.create(level);
        boss.moveTo(MIDDLE.add(offset));
        boss.setPersistenceRequired();
        AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), boss.getRandom());
        AffixedMobs.assign(
                boss,
                Tier.NETHERITE,
                roller.rollKeywords(Tier.NETHERITE, AffixedMobs.typeOf(boss), false),
                false);
        level.addFreshEntity(boss);
        return boss;
    }

    /** Brings the special mobs back to their number. */
    private void topUp(ServerLevel level) {
        mobs.removeIf(mob -> !mob.isAlive() || mob.isRemoved());
        while (mobs.size() < SPECIAL_MOBS) {
            Mob mob = TYPES.get(random.nextInt(TYPES.size())).create(level);
            mob.moveTo(
                    MIDDLE.add(
                            random.nextInt(2 * ARENA - 4) - ARENA + 2,
                            0,
                            random.nextInt(2 * ARENA - 4) - ARENA + 2));
            mob.setPersistenceRequired();
            Tier tier = Tier.values()[Tier.LEATHER.ordinal() + random.nextInt(4)];
            AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), mob.getRandom());
            AffixedMobs.assign(
                    mob, tier, roller.rollKeywords(tier, AffixedMobs.typeOf(mob), false), false);
            level.addFreshEntity(mob);
            mobs.add(mob);
        }
    }

    private void play(Phase now) {
        ServerLevel level = server.overworld();
        boolean travel = now.name.startsWith("travel");
        for (int i = 0; i < players.size(); i++) {
            FakeClient client = players.get(i);
            client.player.setHealth(client.player.getMaxHealth());
            client.player.getFoodData().setFoodLevel(20);
            if (travel && i >= 10) {
                double angle = (i - 10) * Math.PI * 2 / (players.size() - 10);
                client.travel(new Vec3(Math.cos(angle), 0, Math.sin(angle)), FLIGHT);
            } else {
                client.fight(MIDDLE, ARENA - 8);
            }
        }
        if (!fighting) {
            return;
        }
        if (tick % 20 == 0) {
            topUp(level);
            // Bosses stay in the thick of their fight, and in all their phases.
            for (Mob boss : bosses) {
                if (boss.isAlive() && boss.getHealth() < boss.getMaxHealth() * 0.3F) {
                    boss.setHealth(boss.getMaxHealth() * 0.6F);
                }
            }
        }
        if (tick % 200 == 0) {
            command("slop_bosses field place slop_bosses:doom 6 " + (FLOOR + 3) + " -6 10");
        }
        resetArena(level);
    }

    private void command(String command) {
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    /** Builds the other arena up a part at a time, and has it cleared, over and over. */
    private void resetArena(ServerLevel level) {
        if (ArenaReset.isRunning(level)) {
            return;
        }
        int side = 2 * RESET_RADIUS + 1;
        int blocks = side * side * RESET_LAYERS;
        if (filling < 0) {
            filling = 0;
        }
        BlockState state = Blocks.COBBLESTONE.defaultBlockState();
        for (int i = 0; i < FILL_PER_TICK && filling < blocks; i++, filling++) {
            int x = filling % side - RESET_RADIUS;
            int z = filling / side % side - RESET_RADIUS;
            if (x * x + z * z <= RESET_RADIUS * RESET_RADIUS) {
                level.setBlock(
                        new BlockPos(x, FLOOR + 1 + filling / (side * side), RESET_Z + z),
                        state,
                        Block.UPDATE_CLIENTS);
            }
        }
        if (filling >= blocks) {
            filling = -1;
            ArenaReset.start(
                            level,
                            ResourceLocation.fromNamespaceAndPath("slop_testbed", "stress"),
                            new Sweep(List.of(new Vec3(0.5, 0, RESET_Z + 0.5)), 0))
                    .ifPresent(reason -> LOG.warn("The arena reset didn't start: {}", reason));
        }
    }

    /** The combat-only test takes over after the empty arena has loaded. */
    private final class CombatLoad {
        private static final int WARM = 600;
        private static final int MEASURE = 1200;
        private static final int PAIRS = 5;
        private static final List<String> CASES = List.of("duel", "sync", "stagger");
        private String name;
        private int damaged;
        private int sample;
        private int elapsed;
        private CombatTrace trace;
        private final List<Vec3> targets = new ArrayList<>();

        CombatLoad() {
            while (players.size() > 1) {
                var listener = players.removeLast().player.connection;
                listener.disconnect(Component.literal("Duel"));
                server.getConnection()
                        .getConnections()
                        .removeIf(connection -> connection.getPacketListener() == listener);
            }
        }

        private void target(Vec3 at) {
            ServerLevel level = server.overworld();
            Boss boss = Bosses.type("aveline").create(level);
            boss.moveTo(at.x, at.y, at.z, 0, 0);
            boss.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(boss.blockPosition()),
                    MobSpawnType.COMMAND,
                    null);
            fixed(boss);
            bosses.add(boss);
            targets.add(at);
            if (players.size() > 1) {
                for (int side : new int[] {-1, 1}) {
                    for (int i = -1; i <= 1; i++) {
                        Mob mob = EntityType.HUSK.create(level);
                        mob.moveTo(at.add(i * 0.9, 0, side * 1.15));
                        fixed(mob);
                        mobs.add(mob);
                    }
                }
            }
        }

        private void fixed(Mob mob) {
            mob.setNoAi(true);
            mob.setPersistenceRequired();
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            if (!server.overworld().addFreshEntity(mob)) {
                throw new IllegalStateException("Couldn't spawn target");
            }
        }

        private void setup(int scenario) {
            if (scenario == 0) {
                target(MIDDLE);
            } else if (scenario == 1) {
                bosses.forEach(Mob::discard);
                bosses.clear();
                targets.clear();
                while (players.size() < 8) join(players.size());
                for (int x : new int[] {-5, 5}) {
                    for (int z : new int[] {-5, 5}) target(MIDDLE.add(x, 0, z));
                }
            }
            for (int i = 0; i < players.size(); i++) {
                var player = players.get(i).player;
                Vec3 at = targets.get(i / 2).add(i % 2 == 0 ? -2.3 : 2.3, 0, 0);
                player.teleportTo(at.x, at.y, at.z);
                player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            }
        }

        private void sustain(Mob mob) {
            if (!mob.isAlive() || mob.isRemoved()) throw new IllegalStateException("Lost target");
            if (mob.getHealth() < mob.getMaxHealth()) damaged++;
            mob.setHealth(mob.getMaxHealth());
        }

        void step(MinecraftServer ticking) {
            if (ticking != server || sample >= CASES.size() * PAIRS * 2) return;
            int scenario = sample / (PAIRS * 2);
            if (elapsed == 0) {
                int index = sample % (PAIRS * 2);
                if (index == 0) setup(scenario);
                // Reverse the order each pair to share drift between modes.
                boolean record = index % 4 == 1 || index % 4 == 2;
                name = CASES.get(scenario) + (record ? " on " : " off ") + (index / 2 + 1);
                if (record) trace = new CombatTrace(65536);
                LOG.info("Combat load {}", name);
            }
            // Core begins timing at the next tick's start, before this callback.
            if (elapsed == WARM - 1) Recorder.start(server);
            if (elapsed == WARM) {
                FakeClient.KINDS.clear();
                damaged = 0;
            }
            if (elapsed == WARM + MEASURE) {
                end();
                sample++;
                elapsed = 0;
                if (sample == CASES.size() * PAIRS * 2) finish();
                return;
            }
            bosses.forEach(this::sustain);
            mobs.forEach(this::sustain);
            for (int i = 0; i < players.size(); i++) {
                FakeClient client = players.get(i);
                var player = client.player;
                player.setHealth(player.getMaxHealth());
                player.getFoodData().setFoodLevel(20);
                player.getMainHandItem().setDamageValue(0);
                client.fight(targets.get(i / 2), elapsed % 12 == (scenario == 2 ? i * 12 / 8 : 0));
            }
            elapsed++;
        }

        private void end() {
            Snapshot shot = Recorder.snapshot();
            Recorder.stop();
            if (trace != null) {
                trace.close();
                var rows = trace.rows();
                long gaps = rows.stream().filter(row -> row.id().kind().equals("gap")).count();
                table.add(name, "check", "trace_rows", rows.size());
                table.add(name, "check", "trace_gaps", gaps);
                LOG.info("{} trace rows {} gaps {}", name, rows.size(), gaps);
                trace = null;
            }
            if (shot.players() != players.size() || shot.ticks() != MEASURE) {
                throw new IllegalStateException(
                        "Measured " + shot.players() + " players for " + shot.ticks() + " ticks");
            }
            table.add(name, shot);
            double mean = Arrays.stream(shot.tickNanos()).average().orElseThrow() / 1e6;
            table.add(name, "check", "measured_ticks", shot.ticks());
            table.add(name, "check", "bosses", bosses.size());
            table.add(name, "check", "mobs", mobs.size());
            table.add(name, "check", "damaged_target_ticks", damaged);
            outcomes(name);
            notes.add(name + " load " + load());
            LOG.info(
                    "{} mean {} ms, {} ticks, {} players, {} bosses, {} mobs, {} damaged target ticks",
                    name,
                    mean,
                    shot.ticks(),
                    shot.players(),
                    bosses.size(),
                    mobs.size(),
                    damaged);
        }
    }

    private void outcomes(String name) {
        FakeClient.KINDS.forEach((key, value) -> {
            if (key.startsWith(FakeClient.COMMAND)) {
                table.add(name, "commands", key.substring(FakeClient.COMMAND.length()), value);
                LOG.info("{} {} {}", name, key, value);
            }
        });
    }

    private void end(Phase now) {
        Snapshot shot = Recorder.snapshot();
        Recorder.stop();
        table.add(now.name, shot);
        outcomes(now.name);
        if (phase == 0
                && (Boolean.getBoolean("slop.stress.combat")
                        || Files.exists(Path.of("combat-load")))) {
            // step increments phase once more, retiring the general stress driver.
            phase = PHASES.size();
            CombatLoad combat = new CombatLoad();
            ServerTickEvents.START_SERVER_TICK.register(
                    ResourceLocation.fromNamespaceAndPath("slop_testbed", "stress"), combat::step);
        }
        double seconds = shot.ticks() / 20.0;
        table.add(
                now.name,
                "network",
                "compressed_bytes_per_player_second",
                (FakeClient.COMPRESSED.sum() - compressedBefore)
                        / Math.max(1, shot.players())
                        / seconds);
        double receivers = Math.max(1, shot.players());
        FakeClient.KINDS.entrySet().stream()
                .filter(entry -> !entry.getKey().startsWith(FakeClient.COMMAND))
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(6)
                .forEach(kind ->
                        table.add(
                                now.name,
                                "packets per player and second",
                                kind.getKey(),
                                kind.getValue() / receivers / seconds));
        // What shows that the phase did what it says.
        ServerLevel level = server.overworld();
        table.add(
                now.name,
                "check",
                "special_mobs_alive",
                mobs.stream().filter(Mob::isAlive).count());
        table.add(now.name, "check", "bosses_alive", bosses.stream().filter(Mob::isAlive).count());
        table.add(
                now.name,
                "check",
                "swings",
                players.stream().mapToInt(player -> player.swings).sum());
        table.add(
                now.name,
                "check",
                "enemies_hit",
                players.stream().mapToInt(player -> player.hits).sum());
        table.add(now.name, "check", "arena_resets_finished", resets);
        table.add(
                now.name,
                "check",
                "farthest_player_blocks",
                players.stream()
                        .mapToDouble(player ->
                                player.player.position().subtract(MIDDLE).horizontalDistance())
                        .max()
                        .orElse(0));
        table.add(
                now.name,
                "check",
                "arena_reset_ticks",
                shot.part("slop_bosses", "arena reset").serverNanos() > 1_000_000 ? 1 : 0);
        table.add(
                now.name, "check", "chunks_loaded", level.getChunkSource().getLoadedChunksCount());
        notes.add(now.name + ": load " + load());
        PerfCommand.summary(shot).forEach(line -> LOG.info("{}: {}", now.name, line));
    }

    private void finish() {
        phase++;
        search.finish(server.overworld(), table, notes);
        notes.add("load at end " + load());
        String out = System.getProperty("slop.stress");
        Path folder = out.isEmpty() ? PerfCommand.folder() : Path.of(out);
        String against = System.getProperty("slop.stress.against", "");
        try {
            Table earlier = against.isEmpty() ? null : Table.read(Path.of(against));
            Path file =
                    folder.resolve(
                            "stress-"
                                    + LocalDateTime.now()
                                            .format(
                                                    DateTimeFormatter.ofPattern(
                                                            "yyyy-MM-dd_HH-mm-ss"))
                                    + ".tsv");
            table.write(file, notes, earlier);
            Files.copy(
                    file,
                    folder.resolve("stress-last.tsv"),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            LOG.info("Stress test done: {}", file.toAbsolutePath());
        } catch (IOException e) {
            LOG.error("Could not write the table", e);
        }
        server.halt(false);
    }
}
