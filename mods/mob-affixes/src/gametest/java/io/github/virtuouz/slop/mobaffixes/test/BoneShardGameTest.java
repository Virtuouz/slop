package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.player;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.remove;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.BoneShard;
import io.github.virtuouz.slop.mobaffixes.behavior.ThrowShardGoal;
import io.github.virtuouz.slop.mobaffixes.config.BoneShardSettings;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Diamond skeleton throws shards of bone instead of using a bow (#87). */
public final class BoneShardGameTest implements FabricGameTest {
    private static final int ARENAS = 900;
    private static final int HALF = 20;
    // A new player and a new skeleton settle before anything is counted.
    private static final int FIGHT = 800;
    private static final int WIND_UP = 20;
    private static final int THROWS = 2000;
    private static final int DODGED = 40;

    /**
     * The pace of the throw against the bow it replaces: a Diamond stray draws the same bow, and
     * both fight a player 8 blocks away. What they hit and how hard is left to chance, and measured
     * on many more throws below.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = FIGHT + 100, batch = "shard_easy")
    public void throwsAsHardAndAsOftenAsTheBowOnEasy(GameTestHelper helper) {
        compare(helper, Difficulty.EASY, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = FIGHT + 100, batch = "shard_normal")
    public void throwsAsHardAndAsOftenAsTheBowOnNormal(GameTestHelper helper) {
        compare(helper, Difficulty.NORMAL, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = FIGHT + 100, batch = "shard_hard")
    public void throwsAsHardAndAsOftenAsTheBowOnHard(GameTestHelper helper) {
        compare(helper, Difficulty.HARD, 4);
    }

    private static void compare(GameTestHelper helper, Difficulty difficulty, int number) {
        ServerLevel level = helper.getLevel();
        Difficulty before = level.getDifficulty();
        level.getServer().setDifficulty(difficulty, true);
        List<Fight> fights = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            EntityType<? extends AbstractSkeleton> type =
                    i == 0 ? EntityType.STRAY : EntityType.SKELETON;
            fights.add(Fight.of(helper, ARENAS + number + i, type, 8));
        }
        helper.onEachTick(() -> fights.forEach(Fight::tick));
        helper.runAtTickTime(
                FIGHT,
                () -> {
                    level.getServer().setDifficulty(before, true);
                    Fight bow = fights.get(0);
                    Fight shard = fights.get(1);
                    bow.log(difficulty + " bow");
                    shard.log(difficulty + " shard");
                    fights.forEach(fight -> fight.end(helper));
                    TestMobs.near(helper, bow.interval(), shard.interval(), "ticks between shots");
                    helper.assertTrue(!shard.hits.isEmpty(), "no shard hit");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_throws_easy")
    public void hitsAsOftenAndAsHardAsTheArrowOnEasy(GameTestHelper helper) {
        manyThrows(helper, Difficulty.EASY, 13);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_throws_normal")
    public void hitsAsOftenAndAsHardAsTheArrowOnNormal(GameTestHelper helper) {
        manyThrows(helper, Difficulty.NORMAL, 14);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_throws_hard")
    public void hitsAsOftenAndAsHardAsTheArrowOnHard(GameTestHelper helper) {
        manyThrows(helper, Difficulty.HARD, 15);
    }

    /**
     * Arrows of a stray and shards of a skeleton, one after the other at the same player, who
     * stands 8 blocks away. They may differ by five standard errors, which chance does not reach,
     * and by a fiftieth for the two not being one thing.
     */
    private static void manyThrows(GameTestHelper helper, Difficulty difficulty, int number) {
        ServerLevel level = helper.getLevel();
        Difficulty before = level.getDifficulty();
        level.getServer().setDifficulty(difficulty, true);
        Arena arena = Arena.at(level, ARENAS + number, HALF);
        ServerPlayer player = player(helper, arena.spot(0, 8));
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        AbstractSkeleton stray = shooter(arena, EntityType.STRAY);
        AbstractSkeleton skeleton = shooter(arena, EntityType.SKELETON);
        BoneShardSettings settings = SlopMobAffixes.CONFIG.get().tiers().boneShard();
        Volley arrows = new Volley();
        Volley shards = new Volley();
        for (int i = 0; i < THROWS; i++) {
            stray.performRangedAttack(player, 1);
            level.getEntitiesOfClass(AbstractArrow.class, box(arena))
                    .forEach(arrow -> arrows.fly(arrow, player));
            shards.fly(
                    BoneShard.fling(skeleton, player, settings.damage(), settings.speed()), player);
        }
        level.getServer().setDifficulty(before, true);
        stray.discard();
        skeleton.discard();
        remove(helper, player);

        double arrowShare = arrows.share();
        double shardShare = shards.share();
        double arrowMean = arrows.damage().getAverage();
        double shardMean = shards.damage().getAverage();
        SlopMobAffixes.LOGGER.info(
                "MEASURE {} {} throws: arrow hits {}, mean {}; shard hits {}, mean {}",
                difficulty,
                THROWS,
                arrowShare,
                arrowMean,
                shardShare,
                shardMean);
        double shareError =
                Math.sqrt((arrowShare * (1 - arrowShare) + shardShare * (1 - shardShare)) / THROWS);
        double meanError =
                Math.sqrt(
                        arrows.variance() / arrows.hits.size()
                                + shards.variance() / shards.hits.size());
        helper.assertTrue(
                Math.abs(shardShare - arrowShare) <= 5 * shareError + 0.02,
                "hit share: arrow " + arrowShare + ", shard " + shardShare);
        helper.assertTrue(
                Math.abs(shardMean - arrowMean) <= 5 * meanError + 0.02 * arrowMean,
                "damage a hit: arrow " + arrowMean + ", shard " + shardMean);
        helper.succeed();
    }

    private static AbstractSkeleton shooter(
            Arena arena, EntityType<? extends AbstractSkeleton> type) {
        AbstractSkeleton mob = type.create(arena.level());
        mob.moveTo(arena.spot(0, 0));
        mob.setPersistenceRequired();
        mob.setNoAi(true);
        if (type == EntityType.STRAY) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        }
        AffixedMobs.assign(mob, Tier.DIAMOND, List.of(), false);
        arena.level().addFreshEntity(mob);
        return mob;
    }

    /** What a run of single throws did. */
    private static final class Volley {
        private final List<Float> hits = new ArrayList<>();
        private int thrown;

        /** Flies one to its end, all at once. */
        void fly(Projectile projectile, ServerPlayer player) {
            thrown++;
            player.setHealth(1000);
            player.invulnerableTime = 0;
            Vec3 stand = player.position();
            for (int tick = 0; tick < 30 && !projectile.isRemoved(); tick++) {
                projectile.tick();
            }
            projectile.discard();
            player.setDeltaMovement(Vec3.ZERO);
            player.teleportTo(stand.x, stand.y, stand.z);
            float lost = 1000 - player.getHealth();
            if (lost > 0) {
                hits.add(lost);
            }
        }

        double share() {
            return (double) hits.size() / thrown;
        }

        DoubleSummaryStatistics damage() {
            return hits.stream().mapToDouble(Float::doubleValue).summaryStatistics();
        }

        double variance() {
            double mean = damage().getAverage();
            return hits.stream().mapToDouble(hit -> (hit - mean) * (hit - mean)).sum()
                    / hits.size();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "shard")
    public void armComesUpForAsLongAsTheDraw(GameTestHelper helper) {
        Fight fight = Fight.of(helper, ARENAS + 6, EntityType.SKELETON, 8);
        long[] up = {-1};
        helper.onEachTick(() -> {
            int shots = fight.shots.size();
            fight.tick();
            boolean winding = "bone_throw".equals(BossPoses.windingUp(fight.mob));
            if (winding && up[0] < 0) {
                up[0] = fight.ticks;
                helper.assertTrue(fight.mob.isAggressive(), "arms raised");
                helper.assertTrue(fight.mob.getMainHandItem().isEmpty(), "no bow");
            }
            if (fight.shots.size() > shots) {
                TestMobs.near(helper, WIND_UP, fight.ticks - up[0], "wind-up");
                fight.end(helper);
                helper.succeed();
            }
        });
    }

    /** The player steps aside as the shard leaves. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "shard")
    public void aSidestepMissesIt(GameTestHelper helper) {
        dodge(helper, ARENAS + 7, (arena, player) -> {}, arena -> arena.spot(3, 8), 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard")
    public void aWallStopsIt(GameTestHelper helper) {
        dodge(
                helper,
                ARENAS + 8,
                (arena, player) -> arena.fill(-6, 1, 5, 6, 4, 5, Blocks.BEDROCK),
                arena -> arena.spot(0, 8),
                0);
    }

    /**
     * Like an arrow, a shard that passes over the head and comes down behind the player's middle
     * gets past a shield. That is one in a few hundred, so a few are let through here.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "shard")
    public void aShieldStopsIt(GameTestHelper helper) {
        dodge(
                helper,
                ARENAS + 9,
                (arena, player) -> {
                    player.setYRot(180);
                    player.setYHeadRot(180);
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                    player.startUsingItem(InteractionHand.OFF_HAND);
                    // Nobody ticks a test player, and a shield needs a moment.
                    for (int i = 0; i < 8; i++) {
                        player.doTick();
                    }
                },
                arena -> arena.spot(0, 8),
                DODGED / 8);
    }

    /**
     * Shards miss now and then by themselves, so many are thrown: first at a player in the open,
     * then at one who does something about it.
     *
     * @param guard what is done before the second lot
     * @param step where the player is once a shard of the second lot has left
     * @param through how many of the second lot may still hit
     */
    private static void dodge(
            GameTestHelper helper,
            int number,
            BiConsumer<Arena, ServerPlayer> guard,
            Function<Arena, Vec3> step,
            int through) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, number, HALF);
        ServerPlayer player = player(helper, arena.spot(0, 8));
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        AbstractSkeleton skeleton = shooter(arena, EntityType.SKELETON);
        BoneShardSettings settings = SlopMobAffixes.CONFIG.get().tiers().boneShard();
        Volley open = new Volley();
        Volley guarded = new Volley();
        for (int i = 0; i < DODGED; i++) {
            open.fly(
                    BoneShard.fling(skeleton, player, settings.damage(), settings.speed()), player);
        }
        guard.accept(arena, player);
        for (int i = 0; i < DODGED; i++) {
            BoneShard shard =
                    BoneShard.fling(skeleton, player, settings.damage(), settings.speed());
            Vec3 aside = step.apply(arena);
            player.teleportTo(aside.x, aside.y, aside.z);
            guarded.fly(shard, player);
            Vec3 back = arena.spot(0, 8);
            player.teleportTo(back.x, back.y, back.z);
        }
        skeleton.discard();
        remove(helper, player);
        helper.assertTrue(!open.hits.isEmpty(), "none hit in the open");
        helper.assertTrue(guarded.hits.size() <= through, guarded.hits.size() + " hit");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard")
    public void onlyTheDiamondSkeletonLosesTheBow(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 10, HALF);
        Mob diamond = armed(arena, EntityType.SKELETON, Tier.DIAMOND, 0);
        Mob iron = armed(arena, EntityType.SKELETON, Tier.IRON, 3);
        Mob stray = armed(arena, EntityType.STRAY, Tier.DIAMOND, 6);
        Mob bogged = armed(arena, EntityType.BOGGED, Tier.DIAMOND, -3);
        Mob wither = armed(arena, EntityType.WITHER_SKELETON, Tier.DIAMOND, -6);
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(diamond.getMainHandItem().isEmpty(), "Diamond keeps a bow");
                    for (Mob mob : List.of(iron, stray, bogged, wither)) {
                        helper.assertTrue(
                                mob.getMainHandItem().is(Items.BOW),
                                "no bow: " + mob.getType().getDescriptionId());
                    }
                    // A bow from a command goes too.
                    diamond.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                });
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(diamond.getMainHandItem().isEmpty(), "bow given later");
                    helper.assertTrue(dropped(arena, Items.BOW) == 0, "his own bow is dropped");
                    helper.assertFalse(
                            diamond.wantsToPickUp(new ItemStack(Items.BOW)), "picks up a bow");
                    helper.assertFalse(
                            diamond.wantsToPickUp(new ItemStack(Items.IRON_SWORD)), "or a sword");
                    helper.assertTrue(
                            diamond.wantsToPickUp(new ItemStack(Items.IRON_HELMET)), "armor");
                    Mob frozen = diamond.convertTo(EntityType.STRAY, true);
                    helper.assertTrue(
                            frozen.getMainHandItem().is(Items.BOW), "the stray has no bow");
                    List.of(frozen, iron, stray, bogged, wither).forEach(Mob::discard);
                    helper.succeed();
                });
    }

    /** As a world from before this version has it: a Diamond skeleton with its bow. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "shard")
    public void aSavedSkeletonLosesItsBow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS + 11, HALF);
        Mob saved = armed(arena, EntityType.SKELETON, Tier.DIAMOND, 0);
        saved.setGuaranteedDrop(EquipmentSlot.OFFHAND);
        CompoundTag data = new CompoundTag();
        // Not yet disarmed by a tick, and with a bow that a player lost.
        saved.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        saved.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.CROSSBOW));
        saved.save(data);
        saved.discard();
        Mob[] loaded = new Mob[1];
        helper.runAfterDelay(
                2,
                () -> {
                    loaded[0] = (Mob) EntityType.create(data, level).orElseThrow();
                    level.addFreshEntity(loaded[0]);
                });
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(loaded[0].getMainHandItem().isEmpty(), "main hand");
                    helper.assertTrue(loaded[0].getOffhandItem().isEmpty(), "off hand");
                    helper.assertTrue(
                            dropped(arena, Items.CROSSBOW) == 1, "the player's crossbow is lost ");
                    helper.assertTrue(dropped(arena, Items.BOW) == 0, "his own bow is dropped");
                    loaded[0].discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard")
    public void dropsBonesInPlaceOfArrows(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 12, HALF);
        List<Mob> mobs = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            mobs.add(armed(arena, EntityType.SKELETON, Tier.DIAMOND, i % 10 - 5));
        }
        helper.runAfterDelay(2, () -> mobs.forEach(Mob::kill));
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(dropped(arena, Items.ARROW) == 0, "arrows");
                    helper.assertTrue(dropped(arena, Items.BOW) == 0, "bows");
                    helper.assertTrue(dropped(arena, Items.BONE) > 0, "bones");
                    helper.succeed();
                });
    }

    /** A skeleton with a bow and no goals that would take it anywhere. */
    private static Mob armed(
            Arena arena, EntityType<? extends AbstractSkeleton> type, Tier tier, int side) {
        Mob mob = type.create(arena.level());
        mob.moveTo(arena.spot(side, 0));
        mob.setPersistenceRequired();
        mob.setNoAi(true);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        AffixedMobs.assign(mob, tier, List.of(), false);
        arena.level().addFreshEntity(mob);
        return mob;
    }

    private static int dropped(Arena arena, net.minecraft.world.item.Item item) {
        return arena.level().getEntitiesOfClass(ItemEntity.class, box(arena)).stream()
                .filter(entity -> entity.getItem().is(item))
                .mapToInt(entity -> entity.getItem().getCount())
                .sum();
    }

    private static AABB box(Arena arena) {
        BlockPos floor = arena.floor();
        return new AABB(floor).inflate(HALF, 12, HALF);
    }

    /** A skeleton that stands still and fights a player, and what is counted of it. */
    private static final class Fight {
        private final Arena arena;
        private final AbstractSkeleton mob;
        private final ServerPlayer player;
        private final Set<Projectile> seen = new HashSet<>();
        private final List<Long> shots = new ArrayList<>();
        private final List<Float> hits = new ArrayList<>();
        private long ticks;

        private Fight(Arena arena, AbstractSkeleton mob, ServerPlayer player) {
            this.arena = arena;
            this.mob = mob;
            this.player = player;
        }

        static Fight of(
                GameTestHelper helper,
                int number,
                EntityType<? extends AbstractSkeleton> type,
                int ahead) {
            ServerLevel level = helper.getLevel();
            Arena arena = Arena.at(level, number, HALF);
            ServerPlayer player = player(helper, arena.spot(0, ahead));
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            player.setHealth(1000);
            AbstractSkeleton mob = type.create(level);
            mob.moveTo(arena.spot(0, 0));
            mob.setPersistenceRequired();
            mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1));
            // It draws and throws where it stands.
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            AffixedMobs.assign(mob, Tier.DIAMOND, List.of(), false);
            if (type == EntityType.STRAY) {
                mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            }
            level.addFreshEntity(mob);
            mob.removeAllGoals(goal ->
                    !(goal instanceof RangedBowAttackGoal || goal instanceof ThrowShardGoal));
            mob.setTarget(player);
            return new Fight(arena, mob, player);
        }

        void tick() {
            ticks++;
            mob.setTarget(player);
            for (Projectile projectile :
                    arena.level().getEntitiesOfClass(Projectile.class, box(arena))) {
                if (projectile.getOwner() == mob && seen.add(projectile)) {
                    shots.add(ticks);
                    if (mob.getType() == EntityType.SKELETON
                            && !(projectile instanceof BoneShard)) {
                        throw new IllegalStateException("shot " + projectile);
                    }
                }
            }
            float lost = 1000 - player.getHealth();
            if (lost > 0) {
                hits.add(lost);
                player.setHealth(1000);
            }
            // Nobody ticks a test player, whose safety after a hit would never end.
            player.invulnerableTime = 0;
            player.teleportTo(player.getX(), arena.floor().getY() + 1, player.getZ());
        }

        /** The most common number of ticks between two shots. */
        long interval() {
            List<Long> gaps = new ArrayList<>();
            for (int i = 1; i < shots.size(); i++) {
                gaps.add(shots.get(i) - shots.get(i - 1));
            }
            return gaps.stream().sorted().toList().get(gaps.size() / 2);
        }

        DoubleSummaryStatistics damage() {
            return hits.stream().mapToDouble(Float::doubleValue).summaryStatistics();
        }

        void log(String what) {
            DoubleSummaryStatistics damage = damage();
            SlopMobAffixes.LOGGER.info(
                    "MEASURE {}: {} shots, {} ticks apart, {} hits, damage {} to {}, mean {}",
                    what,
                    shots.size(),
                    interval(),
                    hits.size(),
                    damage.getMin(),
                    damage.getMax(),
                    String.format("%.2f", damage.getAverage()));
        }

        void end(GameTestHelper helper) {
            mob.discard();
            seen.forEach(Projectile::discard);
            remove(helper, player);
        }
    }
}
