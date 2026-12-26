package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.Staminas;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * How long each boss takes a scripted lone player, and what its weak state is worth. It does
 * nothing unless asked for, as it takes many minutes:
 *
 * <pre>./gradlew :testbed:runGameTest -Pbalance=vanilla -Pbalance.tiers=netherite</pre>
 *
 * <p>Options: {@code balance} is {@code vanilla} (full Protection IV netherite and a Sharpness V
 * netherite sword) or {@code combat} (the same armor, a sword that a boss dropped, swung through
 * Slop Combat, heavy whenever stamina allows, and a quarter of the boss's hits that can be blocked
 * count as perfect blocks); {@code balance.runs} (5), {@code balance.tiers}, {@code balance.bosses}
 * and {@code balance.players} as comma separated lists; {@code balance.gear=diamond} (nothing
 * enchanted), {@code balance.weapon}, a list of {@code usual}, {@code bow}, {@code plain} (a
 * netherite sword without enchantments), {@code sharpness} (one with Sharpness V, also through Slop
 * Combat) or {@code strong} (a plain sword of ours half as strong again as netherite, with
 * Sharpness V), {@code balance.group} (1), how many players fight together, as a list, and {@code
 * balance.at_once} (36) fights. Against the witch, a player who plays well gets out of reach when
 * the lantern latches on. Config changes to try go in {@code testbed/build/run/gameTest/config}.
 * The player is kept alive, and stands on a flat walled floor next to the boss, which has its title
 * keyword only.
 */
public final class BalanceGameTest implements FabricGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("slop_balance");
    private static final String MODE = System.getProperty("slop.balance", "");
    // Fights run side by side, each on its own floor.
    private static final Path CONFIG_FILE =
            FabricLoader.getInstance().getConfigDir().resolve("slop_mob_affixes.json");
    private static final Path BOSS_CONFIG_FILE =
            FabricLoader.getInstance().getConfigDir().resolve("slop_bosses.json");
    private static final int AT_ONCE = Integer.getInteger("slop.balance.at_once", 36);
    // Unenchanted diamond instead of the netherite, and a bow instead of the sword.
    private static final boolean DIAMOND =
            System.getProperty("slop.balance.gear", "netherite").equals("diamond");
    // A full draw, and the time to aim again.
    private static final int SHOT = 25;
    private static final int APART = 128;
    private static final int HALF = 20;
    private static final int START = 70;
    // A fight this long counts as not won.
    private static final int LIMIT = 24_000;
    // A netherite sword is ready again after this.
    private static final int SWING = 13;

    // More health than this within a tick is the lantern's tether, not the curses.
    private static final float TETHER = 1.5F;
    // Of the boss's hits that a block can stop, this many are blocked perfectly.
    private static final double PERFECT_BLOCKS = 0.25;
    // Who fights which boss, for the blocks.
    private static final Map<UUID, Fight> BLOCKERS = new HashMap<>();

    static {
        // A scripted player can't time a block, so a part of the hits fill the bar as a perfect
        // block would. The damage doesn't matter, as the player is healed anyway.
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, damage, blocked) -> {
            Fight fight = BLOCKERS.get(victim.getUUID());
            if (fight != null
                    && MODE.equals("combat")
                    && source.getEntity() == fight.boss
                    && !source.is(DamageTypeTags.BYPASSES_SHIELD)
                    && !source.is(DamageTypeTags.IS_EXPLOSION)
                    && fight.boss.tickCount - fight.blockedAt >= 10
                    && fight.random.nextDouble() < PERFECT_BLOCKS) {
                fight.blockedAt = fight.boss.tickCount;
                Stagger.add(fight.boss, fight.player, CombatConfig.get().block().perfectStagger());
            }
        });
    }

    /**
     * @param outside the part of the ready swings that are used while the boss isn't exposed
     * @param inside the same while it is
     * @param plays whether the player does what the state asks for
     */
    private enum Style {
        PERFECT(1, 1, true),
        WELL(0.55, 0.9, true),
        IGNORES(0.55, 0.55, false),
        WELL_WITH_MILK(0.55, 0.9, true);

        private final double outside;
        private final double inside;
        private final boolean plays;

        Style(double outside, double inside, boolean plays) {
            this.outside = outside;
            this.inside = inside;
            this.plays = plays;
        }
    }

    /**
     * @param title null for one of Slop Bosses, which is of the one tier it is listed for
     * @param type null for one of those too, as they may not be registered yet
     */
    private record Boss(
            String name,
            @Nullable Keyword title,
            @Nullable EntityType<? extends Mob> type,
            Tier only) {
        Boss(String name, Keyword title, EntityType<? extends Mob> type) {
            this(name, title, type, Tier.NONE);
        }
    }

    private static final List<Boss> BOSSES =
            List.of(
                    new Boss("creeper", Keywords.WALKING_CATACLYSM, EntityType.CREEPER),
                    new Boss("zombie", Keywords.GRAVELORD, EntityType.ZOMBIE),
                    new Boss("skeleton", Keywords.BONE_SOVEREIGN, EntityType.SKELETON),
                    new Boss("spider", Keywords.SILK_TYRANT, EntityType.SPIDER),
                    new Boss("enderman", Keywords.VOID_HERALD, EntityType.ENDERMAN),
                    new Boss("witch", Keywords.HEXMOTHER, EntityType.WITCH),
                    new Boss("evoker", Keywords.ARCHSUMMONER, EntityType.EVOKER),
                    new Boss("frater", null, null, Tier.NETHERITE),
                    new Boss("morwenna", null, null, Tier.NETHER_STAR));

    private static final String FOUND =
            "{id:'slop_weapons:sword',count:1,components:{'slop_weapons:weapon':{"
                    + "base:{damage:1.4873d,speed:1.0704d,reach:1.0202d,durability:1.4615d,block:1.4274d},"
                    + "rarity:'slop_weapons:uncommon',material:'slop_weapons:wither_bone',"
                    + "blade:'slop_weapons:cleaver_blade',handle:'slop_weapons:short_grip',"
                    + "effects:[{id:'slop_weapons:bleeding',share:0.1238d}]}}}";

    private record Cell(Tier tier, Boss boss, Style style, int group, String weapon) {
        boolean bow() {
            return weapon.equals("bow");
        }
    }

    private record Job(Cell cell, int run) {}

    private record Result(
            double seconds,
            double exposed,
            double starts,
            double share,
            double healed,
            double walked,
            int fills,
            boolean won) {}

    private static final class Fight {
        Job job;
        int place;
        Mob boss;
        ServerPlayer player;
        final List<Fight> partners = new ArrayList<>();
        EmbeddedChannel channel;
        Vec3 middle;
        Random random;
        int began;
        int ready;
        int number;
        boolean open;
        boolean taking;
        boolean wasExposed;
        int starts;
        int exposedTicks;
        double dealt;
        double dealtExposed;
        double healed;
        float health;
        double walked;
        Vec3 last;
        int blockedAt;
        int fills;
        double stagger;
        final Map<Entity, Integer> called = new HashMap<>();
    }

    // The config as it was, while a vanilla measurement has it changed.
    private static String kept;
    private static String keptBosses;

    /**
     * Slop Combat is installed here even for a vanilla measurement, so the settings that only hold
     * with it are set to what holds without it.
     */
    @BeforeBatch(batch = "balance")
    public void withoutCombatSettings(ServerLevel level) {
        if (!MODE.equals("vanilla")) {
            return;
        }
        kept = read(CONFIG_FILE);
        JsonObject config = JsonParser.parseString(kept).getAsJsonObject();
        for (String tier : List.of("netherite", "nether_star")) {
            config.getAsJsonObject("tiers")
                    .getAsJsonObject(tier)
                    .addProperty("combat_health_percent", 0);
        }
        JsonObject zombie =
                config.getAsJsonObject("keywords")
                        .getAsJsonObject("gravelord")
                        .getAsJsonObject("values");
        for (String time : List.of("vulnerable_seconds", "unburdened_max_seconds")) {
            zombie.add("combat_" + time, zombie.get(time));
        }
        sameWithCombat(config.getAsJsonObject("minibosses").getAsJsonObject("group"));
        load(config.toString());
        keptBosses = read(BOSS_CONFIG_FILE);
        JsonObject bosses = JsonParser.parseString(keptBosses).getAsJsonObject();
        sameWithCombat(bosses.getAsJsonObject("group"));
        loadBosses(bosses.toString());
    }

    private static void sameWithCombat(JsonObject group) {
        String key = "health_percent_per_extra_player";
        group.add("combat_" + key, group.get(key));
    }

    @AfterBatch(batch = "balance")
    public void combatSettingsAgain(ServerLevel level) {
        if (kept != null) {
            load(kept);
            loadBosses(keptBosses);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void load(String config) {
        load(CONFIG_FILE, config, SlopMobAffixes.CONFIG::load);
    }

    private static void loadBosses(String config) {
        load(
                BOSS_CONFIG_FILE,
                config,
                () ->
                        ConfigFile.all().stream()
                                .filter(file -> file.modId().equals(SlopBosses.MOD_ID))
                                .allMatch(ConfigFile::load));
    }

    private static void load(Path file, String config, BooleanSupplier load) {
        try {
            Files.writeString(file, config);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (!load.getAsBoolean()) {
            throw new IllegalStateException("The config was refused");
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "balance", timeoutTicks = 1_000_000)
    public void measure(GameTestHelper helper) {
        if (MODE.isEmpty()) {
            helper.succeed();
            return;
        }
        if (!MODE.equals("vanilla") && !MODE.equals("combat")) {
            helper.fail("balance is vanilla or combat, not " + MODE);
        }
        ServerLevel level = helper.getLevel();
        Deque<Job> jobs = new ArrayDeque<>(jobs());
        int total = jobs.size();
        int row = 400_000 + (int) (System.nanoTime() % 1000) * 512;
        Fight[] running = new Fight[AT_ONCE];
        Map<Cell, List<Result>> results = new HashMap<>();
        int[] done = {0};
        helper.onEachTick(() -> {
            if (done[0] < 0) {
                return;
            }
            int tick = (int) helper.getTick();
            for (int place = 0; place < AT_ONCE; place++) {
                Fight fight = running[place];
                if (fight == null) {
                    if (!jobs.isEmpty()) {
                        BlockPos floor = new BlockPos(200_000 + place * APART, 40, row);
                        running[place] = start(level, jobs.poll(), place, floor, tick);
                    }
                    continue;
                }
                Result result = step(level, fight, tick);
                if (result != null) {
                    results.computeIfAbsent(fight.job.cell, cell -> new ArrayList<>()).add(result);
                    LOG.info(
                            "run {} {} {} {} #{}: {}",
                            ++done[0],
                            total,
                            fight.job.cell.tier,
                            fight.job.cell.boss.name
                                    + " "
                                    + fight.job.cell.style
                                    + " x"
                                    + fight.job.cell.group
                                    + " "
                                    + fight.job.cell.weapon,
                            fight.job.run,
                            result);
                    end(level, fight);
                    running[place] = null;
                }
            }
            if (done[0] == total) {
                done[0] = -1;
                report(results);
                helper.succeed();
            }
        });
    }

    private static List<Job> jobs() {
        int runs = Integer.parseInt(System.getProperty("slop.balance.runs", "5"));
        List<String> tiers = option("tiers", "netherite,nether_star");
        List<String> bosses =
                option("bosses", "creeper,zombie,skeleton,spider,enderman,witch,evoker");
        List<String> groups = option("group", "1");
        List<String> styles = option("players", "perfect,well,ignores,well_with_milk");
        List<String> weapons = option("weapon", "usual");
        List<Job> jobs = new ArrayList<>();
        for (Tier tier : new Tier[] {Tier.NETHERITE, Tier.NETHER_STAR}) {
            for (Boss boss : BOSSES) {
                for (Style style : Style.values()) {
                    boolean wanted =
                            tiers.contains(tier.name().toLowerCase(java.util.Locale.ROOT))
                                    && (boss.only == Tier.NONE || boss.only == tier)
                                    && bosses.contains(boss.name)
                                    && styles.contains(
                                            style.name().toLowerCase(java.util.Locale.ROOT))
                                    // Only the witch's curses can be drunk away.
                                    && (style != Style.WELL_WITH_MILK || boss.name.equals("witch"));
                    for (String group : groups) {
                        for (String weapon : weapons) {
                            Cell cell =
                                    new Cell(tier, boss, style, Integer.parseInt(group), weapon);
                            for (int run = 0; wanted && run < runs; run++) {
                                jobs.add(new Job(cell, run));
                            }
                        }
                    }
                }
            }
        }
        return jobs;
    }

    private static List<String> option(String name, String otherwise) {
        return Arrays.asList(System.getProperty("slop.balance." + name, otherwise).split(","));
    }

    private static Fight start(ServerLevel level, Job job, int place, BlockPos floor, int tick) {
        arena(level, floor);
        Fight fight = new Fight();
        fight.job = job;
        fight.place = place;
        fight.middle = Vec3.atBottomCenterOf(floor.above());
        fight.random = new Random(1000 * job.run + job.cell.boss.name.hashCode());
        player(level, fight, fight.middle.add(0, 0, 3));
        equip(level, fight.player, job.cell);
        var type = job.cell.boss.type;
        Mob boss = (type == null ? Bosses.type(job.cell.boss.name) : type).create(level);
        boss.moveTo(fight.middle);
        boss.setPersistenceRequired();
        if (job.cell.boss.title != null) {
            AffixedMobs.assign(boss, job.cell.tier, List.of(job.cell.boss.title), false);
        }
        level.addFreshEntity(boss);
        fight.boss = boss;
        BLOCKERS.put(fight.player.getUUID(), fight);
        fight.health = boss.getHealth();
        fight.began = tick + START;
        fight.ready = fight.began;
        fight.last = fight.middle;
        for (int i = 1; i < job.cell.group; i++) {
            Fight partner = new Fight();
            partner.job = job;
            partner.boss = boss;
            partner.middle = fight.middle;
            partner.random = new Random(fight.random.nextLong());
            player(level, partner, fight.middle.add(i, 0, 3));
            equip(level, partner.player, job.cell);
            partner.ready = fight.began + SWING * i / job.cell.group;
            BLOCKERS.put(partner.player.getUUID(), partner);
            fight.partners.add(partner);
        }
        return fight;
    }

    private static Result step(ServerLevel level, Fight fight, int tick) {
        Mob boss = fight.boss;
        ServerPlayer player = fight.player;
        // As its connection would: cooldowns, effects and what is held.
        player.doTick();
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        for (Fight partner : fight.partners) {
            partner.player.doTick();
            partner.player.setHealth(partner.player.getMaxHealth());
            partner.player.getFoodData().setFoodLevel(20);
            if (tick % 20 == 0) {
                partner.channel.releaseOutbound();
                partner.channel.releaseInbound();
            }
        }
        if (tick % 20 == 0) {
            fight.channel.releaseOutbound();
            fight.channel.releaseInbound();
        }
        // Only the floor's chunks are sure to tick.
        if (boss.position().distanceTo(fight.middle) > HALF - 4) {
            boss.moveTo(fight.middle);
            fight.last = fight.middle;
        }
        if (tick + 1 >= fight.began
                && boss instanceof io.github.virtuouz.slop.bosses.entity.Boss own
                && own.isArriving()) {
            fight.began++;
            fight.ready++;
            fight.partners.forEach(partner -> partner.ready++);
        }
        if (tick < fight.began) {
            // The boss waits for its opponent to be ready.
            boss.setHealth(boss.getMaxHealth());
            fight.health = boss.getHealth();
            return null;
        }
        boolean exposed =
                boss instanceof io.github.virtuouz.slop.bosses.entity.Boss own
                        ? own.isWeak()
                        : Behaviors.isExposed(boss);
        if (exposed) {
            fight.exposedTicks++;
            if (!fight.wasExposed) {
                fight.starts++;
            }
        } else {
            fight.walked += boss.position().subtract(fight.last).horizontalDistance();
        }
        fight.wasExposed = exposed;
        fight.last = boss.position();
        float gained = boss.getHealth() - fight.health;
        fight.healed += Math.max(0, gained);
        if (gained >= TETHER
                && fight.job.cell.style.plays
                && fight.job.cell.boss.name.equals("witch")) {
            stepAway(fight, tick);
        }
        float before = boss.getHealth();
        if (boss.isAlive()) {
            act(level, fight, tick, exposed);
        }
        for (Fight partner : fight.partners) {
            if (boss.isAlive()) {
                act(level, partner, tick, exposed);
            }
        }
        float lost = before - Math.max(0, boss.getHealth());
        // What lingers, such as bleeding, took it since the last tick.
        lost += Math.max(0, fight.health - before);
        fight.dealt += lost;
        if (exposed) {
            fight.dealtExposed += lost;
        }
        fight.health = boss.getHealth();
        if (tick % 20 == 0) {
            followers(fight, tick, exposed);
        }
        if (MODE.equals("combat")) {
            double points = StaggerBars.points(boss);
            // It falls slowly by itself, so a sudden drop is a full bar.
            if (fight.stagger - points > 20) {
                fight.fills++;
            }
            fight.stagger = points;
        }
        if (boss.isAlive() && tick - fight.began < LIMIT) {
            return null;
        }
        double ticks = Math.max(1, tick - fight.began);
        return new Result(
                ticks / 20,
                fight.exposedTicks / ticks,
                fight.starts,
                fight.dealt == 0 ? 0 : fight.dealtExposed / fight.dealt,
                fight.healed,
                // Blocks a minute outside the weak state: near 0 means it stood still.
                fight.walked / Math.max(1, ticks - fight.exposedTicks) * 1200,
                fight.fills,
                !boss.isAlive());
    }

    /**
     * The witch's lantern has latched on, which her health jumping shows. A player who plays well
     * gets out of its reach, and loses the time that takes.
     */
    private static void stepAway(Fight fight, int tick) {
        Vec3 way = fight.middle.subtract(fight.boss.position()).multiply(1, 0, 1);
        way = way.lengthSqr() < 1 ? new Vec3(1, 0, 0) : way.normalize();
        Vec3 spot = fight.boss.position().add(way.scale(16));
        fight.player.teleportTo(spot.x, fight.middle.y, spot.z);
        fight.open = false;
        fight.ready = Math.max(fight.ready, tick + 30);
    }

    /** The player stands by the boss and uses the swing if it is ready and they are that quick. */
    private static void act(ServerLevel level, Fight fight, int tick, boolean exposed) {
        Mob boss = fight.boss;
        ServerPlayer player = fight.player;
        Style style = fight.job.cell.style;
        boolean combat = MODE.equals("combat");
        if (combat && fight.open) {
            stand(level, fight, exposed);
            if (Swings.hits(player, fight.number, List.of(boss.getId()))) {
                fight.open = false;
            }
        }
        if (tick < fight.ready) {
            return;
        }
        // The combat engine refuses a swing while the last one lasts. Whether the player takes
        // this one is decided once, not again on every tick it is refused.
        if (style == Style.WELL_WITH_MILK) {
            var curse = player.getEffect(MobEffects.UNLUCK);
            // Three marks of eight seconds: time to drink, which takes 32 ticks.
            if (curse != null && curse.getDuration() > 320) {
                player.removeAllEffects();
                fight.ready = tick + 32;
                return;
            }
        }
        if (!fight.taking
                && fight.random.nextDouble() >= (exposed ? style.inside : style.outside)) {
            fight.ready = tick + SWING;
            return;
        }
        // A swing goes to a follower that has all but reached the kneeling evoker.
        if (style.plays && exposed && fight.job.cell.boss.name.equals("evoker")) {
            for (Mob called : Summons.of(boss)) {
                if (called.distanceTo(boss) < 4) {
                    called.discard();
                    fight.ready = tick + SWING;
                    return;
                }
            }
        }
        stand(level, fight, exposed);
        if (fight.job.cell.bow()) {
            player.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
            ItemStack bow = player.getMainHandItem();
            bow.releaseUsing(level, player, bow.getUseDuration(player) - 20);
            fight.ready = tick + SHOT;
        } else if (!combat) {
            player.attack(boss);
            player.swing(InteractionHand.MAIN_HAND);
            fight.ready = tick + SWING;
        } else if (Swings.attack(
                player,
                fight.number + 1,
                Staminas.get(player) >= CombatConfig.get().heavyCost()
                        ? AttackMessage.HEAVY
                        : AttackMessage.LIGHT)) {
            fight.number++;
            fight.open = true;
            fight.taking = false;
        } else {
            fight.taking = true;
        }
    }

    private static void stand(ServerLevel level, Fight fight, boolean exposed) {
        Mob boss = fight.boss;
        ServerPlayer player = fight.player;
        Vec3 side = Vec3.directionFromRotation(0, boss.yBodyRot);
        // Behind the zombie that has dropped its gravestone, where it can: it keeps turning.
        if (fight.job.cell.style.plays
                && exposed
                && fight.job.cell.boss.name.equals("zombie")
                && fight.random.nextDouble() < 0.6) {
            side = side.scale(-1);
        }
        Vec3 spot =
                boss.position()
                        .add(side.scale(boss.getBbWidth() / 2 + (fight.job.cell.bow() ? 10 : 1.5)));
        Vec3 aim =
                boss.getBoundingBox().getCenter().subtract(spot.add(0, player.getEyeHeight(), 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance()));
        player.teleportTo(level, spot.x, spot.y, spot.z, yaw, pitch);
        player.setOnGround(true);
    }

    /** Followers are dealt with after 5 seconds, except by one who lets the evoker sacrifice. */
    private static void followers(Fight fight, int tick, boolean exposed) {
        if (exposed && !fight.job.cell.style.plays) {
            return;
        }
        for (Mob mob : Summons.of(fight.boss)) {
            if (tick - fight.called.computeIfAbsent(mob, m -> tick) >= 100) {
                mob.discard();
            }
        }
    }

    private static void end(ServerLevel level, Fight fight) {
        Summons.of(fight.boss).forEach(Mob::discard);
        fight.boss.discard();
        BLOCKERS.remove(fight.player.getUUID());
        level.getServer().getPlayerList().remove(fight.player);
        for (Fight partner : fight.partners) {
            BLOCKERS.remove(partner.player.getUUID());
            level.getServer().getPlayerList().remove(partner.player);
        }
    }

    private static void report(Map<Cell, List<Result>> results) {
        LOG.info(
                "table | tier | boss | player | group | weapon | fight s | ignored x | exposed % | starts"
                        + " | damage in state % | healed | walked/min | bar fills | not won");
        results.keySet().stream()
                .sorted((a, b) -> {
                    int by = a.tier.compareTo(b.tier);
                    by = by != 0 ? by : BOSSES.indexOf(a.boss) - BOSSES.indexOf(b.boss);
                    by = by != 0 ? by : a.style.compareTo(b.style);
                    by = by != 0 ? by : Integer.compare(a.group, b.group);
                    return by != 0 ? by : a.weapon.compareTo(b.weapon);
                })
                .forEach(cell -> {
                    List<Result> runs = results.get(cell);
                    LOG.info(
                            "table | {} | {} | {} | {} | {} | {} | {} | {} | {} | {} | {} | {} | {} | {}",
                            cell.tier,
                            cell.boss.name,
                            cell.style,
                            cell.group,
                            cell.weapon,
                            spread(runs, Result::seconds),
                            cell.style == Style.IGNORES ? ratio(results, cell) : "",
                            spread(runs, r -> r.exposed * 100),
                            spread(runs, Result::starts),
                            spread(runs, r -> r.share * 100),
                            spread(runs, Result::healed),
                            spread(runs, Result::walked),
                            spread(runs, Result::fills),
                            runs.stream().filter(r -> !r.won).count());
                });
    }

    /** How much longer the fight takes than for one who plays the state. */
    private static String ratio(Map<Cell, List<Result>> results, Cell cell) {
        List<Result> well =
                results.get(new Cell(cell.tier, cell.boss, Style.WELL, cell.group, cell.weapon));
        return well == null
                ? ""
                : String.format(
                        java.util.Locale.ROOT,
                        "%.2f",
                        median(results.get(cell), Result::seconds) / median(well, Result::seconds));
    }

    private static double median(List<Result> runs, ToDoubleFunction<Result> of) {
        double[] sorted = runs.stream().mapToDouble(of).sorted().toArray();
        return (sorted[(sorted.length - 1) / 2] + sorted[sorted.length / 2]) / 2;
    }

    private static String spread(List<Result> runs, ToDoubleFunction<Result> of) {
        double[] sorted = runs.stream().mapToDouble(of).sorted().toArray();
        return String.format(
                java.util.Locale.ROOT,
                "%.0f (%.0f-%.0f)",
                median(runs, of),
                sorted[0],
                sorted[sorted.length - 1]);
    }

    private static void equip(ServerLevel level, ServerPlayer player, Cell cell) {
        EquipmentSlot[] slots = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };
        Item[] armor = {
            DIAMOND ? Items.DIAMOND_HELMET : Items.NETHERITE_HELMET,
            DIAMOND ? Items.DIAMOND_CHESTPLATE : Items.NETHERITE_CHESTPLATE,
            DIAMOND ? Items.DIAMOND_LEGGINGS : Items.NETHERITE_LEGGINGS,
            DIAMOND ? Items.DIAMOND_BOOTS : Items.NETHERITE_BOOTS
        };
        for (int i = 0; i < slots.length; i++) {
            player.setItemSlot(
                    slots[i],
                    DIAMOND
                            ? new ItemStack(armor[i])
                            : enchanted(level, armor[i], Enchantments.PROTECTION, 4));
        }
        ItemStack weapon =
                MODE.equals("combat")
                        ? found(level)
                        : enchanted(level, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5);
        if (DIAMOND) {
            weapon = new ItemStack(Items.DIAMOND_SWORD);
        }
        if (cell.bow()) {
            weapon = enchanted(level, Items.BOW, Enchantments.POWER, 5);
        }
        weapon =
                switch (cell.weapon) {
                    case "plain" -> new ItemStack(Items.NETHERITE_SWORD);
                    case "sharpness" ->
                            enchanted(level, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5);
                    case "strong" -> strong(level);
                    default -> weapon;
                };
        player.getInventory().setItem(player.getInventory().selected, weapon);
        // Far more than a player has, so that no blow ends the fight.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
    }

    private static ItemStack enchanted(
            ServerLevel level, Item item, ResourceKey<Enchantment> key, int power) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key),
                power);
        return stack;
    }

    private static ItemStack strong(ServerLevel level) {
        ItemStack sword = enchanted(level, WeaponItems.SWORD, Enchantments.SHARPNESS, 5);
        sword.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.9,
                                Optional.empty(),
                                // Without a material it would wear out in a long fight.
                                Optional.of(
                                        ResourceLocation.fromNamespaceAndPath(
                                                "slop_weapons", "iron")),
                                Optional.empty(),
                                Optional.empty(),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                1)));
        Weapons.refresh(sword, level.registryAccess());
        return sword;
    }

    /**
     * What a boss usually gives, always the same one. In damage per second it is in the middle of
     * what Nether Star bosses dropped in 46 tries.
     */
    private static ItemStack found(ServerLevel level) {
        try {
            ItemStack sword =
                    ItemStack.parseOptional(level.registryAccess(), TagParser.parseTag(FOUND));
            Weapons.refresh(sword, level.registryAccess());
            return sword;
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void arena(ServerLevel level, BlockPos floor) {
        ChunkPos from = new ChunkPos(floor.offset(-HALF, 0, -HALF));
        ChunkPos to = new ChunkPos(floor.offset(HALF, 0, HALF));
        ChunkPos.rangeClosed(from, to).forEach(c -> level.setChunkForced(c.x, c.z, true));
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        floor.offset(-HALF, 0, -HALF), floor.offset(HALF, 10, HALF))) {
            boolean solid =
                    pos.getY() == floor.getY()
                            || Math.abs(pos.getX() - floor.getX()) == HALF
                            || Math.abs(pos.getZ() - floor.getZ()) == HALF;
            level.setBlock(pos, (solid ? Blocks.BEDROCK : Blocks.AIR).defaultBlockState(), 2);
        }
        level.getEntitiesOfClass(
                        Entity.class,
                        new net.minecraft.world.phys.AABB(floor).inflate(HALF + 4),
                        entity -> !(entity instanceof ServerPlayer))
                .forEach(Entity::discard);
    }

    private static void player(ServerLevel level, Fight fight, Vec3 spot) {
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "balance"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        fight.channel = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        fight.player = player;
    }
}
