package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.beast.BeastAttacks;
import io.github.virtuouz.slop.bosses.beast.Boxes;
import io.github.virtuouz.slop.bosses.beast.PoolStage;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** The eclipse's beast: that all she does can be seen, stepped out of, and ends well. */
public final class BeastGameTest implements FabricGameTest {
    private static final int READY = 60;
    private static final Set<UUID> DOWN = ConcurrentHashMap.newKeySet();

    static {
        io.github.virtuouz.slop.core.api.combat.Downed.when(
                player -> DOWN.contains(player.getUUID()));
    }

    /** Her own file, but this attack is as it is told and the others don't come by themselves. */
    private static void only(Boss boss, String attack, String settings) {
        boss.attacks()
                .setRules(
                        FightFiles.with(
                                SlopBosses.id("morwenna_beast"),
                                """
                                {"first_pause_seconds": 600, "attacks": {
                                "reach": {"first": false, "weight": 0},
                                "swipes": {"weight": 0}, "pool": {"weight": 0},
                                "volley": {"weight": 0}, "%s": {"settings": {%s}}}}
                                """
                                        .formatted(attack, settings)));
    }

    private static Boss beast(Scene scene, double x, double z, long seed) {
        Boss boss = scene.boss("morwenna_beast", x, z);
        boss.getRandom().setSeed(seed);
        return boss;
    }

    private static void cast(Scene scene, Boss boss, String attack) {
        String problem = boss.attacks().cast(attack);
        scene.check(problem == null, "She begins " + attack + ": " + problem);
    }

    private static ServerPlayer sturdy(Scene scene, double x, double z) {
        ServerPlayer player = scene.player(x, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        return player;
    }

    private static double lost(ServerPlayer player) {
        return player.getMaxHealth() - player.getHealth();
    }

    private static List<AttackEffect> effects(Scene scene) {
        return scene.level.getEntitiesOfClass(
                AttackEffect.class, new AABB(scene.floor).inflate(60));
    }

    /** In every tick from this one, until it says that all is done. */
    private static void each(Scene scene, int from, int to, java.util.function.IntConsumer step) {
        for (int i = from; i <= to; i++) {
            int now = i;
            scene.after(i, () -> step.accept(now));
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void aSwipeWarnsHitsOnceAndLeavesAHarmlessSlash(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1394);
        ServerPlayer stays = sturdy(scene, 0, 3.5);
        ServerPlayer late = sturdy(scene, 0, 20);
        ServerPlayer behind = sturdy(scene, 0, -3);
        Boss boss = scene.still("morwenna_beast", 0, 0);
        // The one she turns to.
        only(boss, "swipes", "\"least\": 1, \"most\": 1, \"damage\": 20, \"both_damage\": 20");
        int[] hit = new int[1];
        scene.after(READY, () -> cast(scene, boss, "swipes"));
        each(
                scene,
                READY + 1,
                READY + 60,
                now -> {
                    if (hit[0] == 0 && lost(stays) + lost(behind) > 0) {
                        hit[0] = now;
                        scene.check(now - READY >= 15, "Warned for " + (now - READY));
                        AttackEffect slash = effects(scene).get(0);
                        scene.check(slash.age() >= 8, "Its edge was to be seen");
                    }
                    if (hit[0] > 0 && now == hit[0] + 4) {
                        // Into the slash, which is still there.
                        scene.check(!effects(scene).isEmpty(), "The slash is still seen");
                        scene.move(
                                late, (lost(stays) > 0 ? stays : behind).position().add(0.4, 0, 0));
                    }
                });
        scene.after(
                READY + 62,
                () -> {
                    scene.check(hit[0] > 0, "It hit");
                    scene.check(lost(stays) == 0 || lost(behind) == 0, "Not before and behind her");
                    scene.near(lost(late), 0, 0, "The slash doesn't hurt any more");
                    scene.check(effects(scene).isEmpty(), "And is gone");
                    scene.check(!boss.attacks().isBusy(), "She is done");
                    scene.end();
                });
    }

    /**
     * In the middle of every lunge, aimed at where her head is drawn then. That the table says
     * where it is drawn, BoxesTest checks.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void aBlowOnHerHeadHitsWhileSheLunges(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1404);
        ServerPlayer player = sturdy(scene, 0, 9);
        Boss boss = scene.still("morwenna_beast", 0, 0);
        only(boss, "swipes", "");
        // With the tick at which the pose of its blow has come.
        Map<String, Integer> clips =
                new TreeMap<>(
                        Map.of(
                                "swipe_right", 18,
                                "swipe_left", 18,
                                "swipe_right_follow", 14,
                                "swipe_left_follow", 14,
                                "swipe_both", 20,
                                "swipe_both_follow", 16,
                                "swipe_both_follow_left", 16,
                                "uppercut", 4,
                                "pool_swipe", 7,
                                "portal_dash", 4));
        int each = 34;
        int begin = READY;
        for (Map.Entry<String, Integer> entry : clips.entrySet()) {
            String clip = entry.getKey();
            int ticks = entry.getValue();
            scene.after(begin, () -> boss.play(clip, 26));
            scene.after(
                    begin + ticks,
                    () -> {
                        scene.check(boss.stance().clip().equals(clip), "She shows " + clip);
                        Vec3 at = Boxes.at(clip, "head", boss.stance().second() * 20);
                        Vec3 front = Vec3.directionFromRotation(0, boss.yBodyRot);
                        Vec3 head =
                                boss.position()
                                        .add(front.scale(at.z))
                                        .add(-front.z * at.x, at.y + 0.85, front.x * at.x);
                        Vec3 eye = head.add(front.scale(2.5));
                        EntityHitResult hit =
                                ProjectileUtil.getEntityHitResult(
                                        player,
                                        eye,
                                        head,
                                        new AABB(eye, head).inflate(2),
                                        one -> one instanceof BossPart part && isHead(part),
                                        9);
                        scene.check(hit != null, "The blow finds her head in " + clip);
                        float before = boss.getHealth();
                        hit.getEntity().hurt(player.damageSources().playerAttack(player), 5);
                        scene.check(boss.getHealth() < before, "And hurts her in " + clip);
                    });
            begin += each;
        }
        scene.after(
                begin,
                () -> {
                    Vec3 at = boss.part("head").position().subtract(boss.position());
                    scene.near(at.y, 3.6, 0.5, "Then it is where it was, but for her twitches");
                    scene.end();
                });
    }

    private static boolean isHead(BossPart part) {
        return part.partName().equals("head");
    }

    /** The three ways out come one after another, each once. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 600)
    public void eachWayOutOfThePoolHitsWhoStandsStill(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1395);
        ServerPlayer player = sturdy(scene, 0, 4);
        Boss boss = beast(scene, 0, -4, 5);
        only(boss, "pool", "\"least\": 3, \"most\": 3");
        Set<String> causes = new HashSet<>();
        int[] marked = new int[1];
        scene.after(READY, () -> cast(scene, boss, "pool"));
        each(
                scene,
                READY + 1,
                READY + 400,
                now -> {
                    if (player.getLastDamageSource() != null) {
                        causes.add(player.getLastDamageSource().getMsgId());
                    }
                    for (AttackEffect effect : effects(scene)) {
                        if (effect.isKind(BeastAttacks.POOL)
                                && effect.stage() == PoolStage.HUNTS
                                && effect.shape().getInt("prey") == player.getId()) {
                            marked[0]++;
                        }
                    }
                    scene.move(player, new Vec3(player.getX(), scene.spot(0, 0).y, player.getZ()));
                });
        scene.after(
                READY + 401,
                () -> {
                    scene.check(
                            causes.equals(
                                    Set.of(
                                            "slop_bosses.eclipse_scythe",
                                            "slop_bosses.eclipse_rising",
                                            "slop_bosses.eclipse_dash")),
                            "All three: " + causes);
                    scene.check(marked[0] >= 3 * 15, "The hunted one is marked: " + marked[0]);
                    scene.check(!boss.attacks().isBusy() && !boss.isGone(), "She is back");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 700)
    public void thePoolHuntsEveryoneInTurnButNobodyWhoIsDown(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1396);
        List<ServerPlayer> players =
                List.of(sturdy(scene, -8, 6), sturdy(scene, 0, 10), sturdy(scene, 8, 6));
        ServerPlayer down = sturdy(scene, 2, 0);
        DOWN.add(down.getUUID());
        Boss boss = beast(scene, 0, -6, 7);
        only(boss, "pool", "\"least\": 4, \"most\": 4");
        List<Integer> hunted = new ArrayList<>();
        scene.after(READY, () -> cast(scene, boss, "pool"));
        each(
                scene,
                READY + 1,
                READY + 560,
                now -> {
                    for (AttackEffect effect : effects(scene)) {
                        int prey = effect.shape().getInt("prey");
                        if (effect.isKind(BeastAttacks.POOL)
                                && effect.stage() == PoolStage.HUNTS
                                && prey > 0
                                && (hunted.isEmpty() || hunted.getLast() != prey)) {
                            hunted.add(prey);
                        }
                    }
                });
        scene.after(
                READY + 561,
                () -> {
                    DOWN.remove(down.getUUID());
                    scene.near(hunted.size(), 4, 0, "Another one each time, of four dives");
                    for (ServerPlayer one : players) {
                        scene.check(hunted.contains(one.getId()), "Everyone who stands");
                    }
                    scene.check(!hunted.contains(down.getId()), "Not who is down");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void whoStandsCloseToHerOrBehindAWallIsSafeFromTheVolley(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1397);
        ServerPlayer outside = sturdy(scene, 0, 8);
        ServerPlayer close = sturdy(scene, 1, 12);
        ServerPlayer sheltered = sturdy(scene, 2, 12);
        Boss boss = beast(scene, 0, -4, 3);
        only(boss, "volley", "\"weak_seconds\": 3");
        boolean[] was = new boolean[2];
        Set<String> by = new HashSet<>();
        scene.after(READY, () -> cast(scene, boss, "volley"));
        each(
                scene,
                READY + 1,
                READY + 200,
                now -> {
                    AttackEffect ring =
                            effects(scene).stream()
                                    .filter(one -> one.isKind(BeastAttacks.VOLLEY))
                                    .findFirst()
                                    .orElse(null);
                    if (ring != null && ring.age() == 1) {
                        scene.check(!boss.isGone(), "She is to be seen as soon as her ring is");
                        scene.check(
                                outside.distanceTo(boss) > 6, "At a distance: " + boss.position());
                        scene.move(close, boss.position().add(0, 0, 3.2));
                        // A cell of stone, far enough out that only orbs matter.
                        Vec3 to =
                                boss.position()
                                        .add(boss.getX() > scene.floor.getX() ? -9 : 9, 0, 0);
                        BlockPos cell = BlockPos.containing(to);
                        for (BlockPos pos :
                                BlockPos.betweenClosed(
                                        cell.offset(-2, 0, -2), cell.offset(2, 3, 2))) {
                            boolean inside =
                                    Math.abs(pos.getX() - cell.getX()) < 2
                                            && Math.abs(pos.getZ() - cell.getZ()) < 2
                                            && pos.getY() < cell.getY() + 3;
                            if (!inside) {
                                scene.level.setBlock(
                                        pos,
                                        Blocks.STONE.defaultBlockState(),
                                        Block.UPDATE_CLIENTS);
                            }
                        }
                        scene.move(sheltered, Vec3.atBottomCenterOf(cell));
                        was[0] = true;
                    }
                    was[1] |= boss.isWeak();
                    if (outside.getLastDamageSource() != null) {
                        by.add(outside.getLastDamageSource().getMsgId());
                    }
                });
        scene.after(
                READY + 201,
                () -> {
                    scene.check(was[0], "The ring showed");
                    scene.check(lost(outside) > 0, "An orb is thrown at whoever is outside");
                    scene.check(by.equals(Set.of("slop_bosses.eclipse_orb")), "By an orb: " + by);
                    scene.near(lost(close), 0, 0, "In the ring");
                    scene.near(lost(sheltered), 0, 0, "Behind stone");
                    scene.check(was[1], "She was weak after it");
                    scene.check(!boss.isWeak(), "And no longer is");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void sheComesBackIfTheServerStopsWhileSheIsUnderTheGround(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1398);
        sturdy(scene, 0, 12);
        Boss boss = beast(scene, 0, -8, 3);
        only(boss, "pool", "\"least\": 1, \"most\": 1");
        CompoundTag saved = new CompoundTag();
        Boss[] back = new Boss[1];
        Vec3[] dived = new Vec3[1];
        scene.after(
                READY,
                () -> {
                    cast(scene, boss, "pool");
                    dived[0] = boss.position();
                });
        scene.after(
                READY + 32,
                () -> {
                    scene.check(boss.isGone(), "She is under the ground");
                    boss.saveWithoutId(saved);
                    boss.discard();
                });
        scene.after(
                READY + 40,
                () -> {
                    back[0] = Bosses.type("morwenna_beast").create(scene.level);
                    back[0].load(saved);
                    scene.level.addFreshEntity(back[0]);
                    scene.keep(back[0]);
                });
        scene.after(
                READY + 46,
                () -> {
                    scene.check(!back[0].isGone(), "She is there again");
                    scene.check(
                            back[0].position().distanceTo(dived[0]) < 1,
                            "Where she dived: " + back[0].position());
                    scene.end();
                });
    }

    /** Walls, pillars, a low roof, lava, water and holes down to the void. */
    private static void ruin(Scene scene) {
        for (int x = -23; x <= 23; x++) {
            for (int z = -23; z <= 23; z++) {
                BlockPos floor = scene.floor.offset(x, 0, z);
                int cellX = Math.floorDiv(x + 23, 6);
                int cellZ = Math.floorDiv(z + 23, 6);
                int inX = Math.floorMod(x + 23, 6);
                int inZ = Math.floorMod(z + 23, 6);
                BlockState what = null;
                switch ((cellX * 3 + cellZ * 5) % 7) {
                    case 0 -> what = inX < 4 && inZ < 4 ? Blocks.AIR.defaultBlockState() : null;
                    case 1 -> what = inX < 4 && inZ < 4 ? Blocks.LAVA.defaultBlockState() : null;
                    case 2 -> what = inX < 4 && inZ < 4 ? Blocks.WATER.defaultBlockState() : null;
                    case 3 -> {
                        if (inX < 2 && inZ < 2) {
                            column(scene, floor, 1, 6);
                        }
                    }
                    case 4 -> {
                        column(scene, floor, 4, 4);
                    }
                    case 5 -> column(scene, floor, 1, 1 + Math.min(inX, 5 - inX) / 2);
                    default -> {}
                }
                if (what != null) {
                    if (!what.isAir()) {
                        scene.level.setBlock(
                                floor.below(),
                                Blocks.BEDROCK.defaultBlockState(),
                                Block.UPDATE_CLIENTS);
                    }
                    scene.level.setBlock(floor, what, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static void column(Scene scene, BlockPos floor, int from, int to) {
        for (int y = from; y <= to; y++) {
            scene.level.setBlock(
                    floor.above(y), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 2200)
    public void inARuinSheNeverEndsInAWallOrAHoleAndAlwaysGetsToThem(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1399);
        ruin(scene);
        List<Vec3> spots = new ArrayList<>();
        for (int x = -20; x <= 20; x += 5) {
            for (int z = -20; z <= 20; z += 5) {
                Vec3 at = scene.spot(x + 0.5, z + 0.5);
                BlockPos pos = BlockPos.containing(at);
                if (scene.level.getBlockState(pos.below()).is(Blocks.BEDROCK)
                        && scene.level.getBlockState(pos).isAir()) {
                    spots.add(at);
                }
            }
        }
        ServerPlayer player = scene.player(0, 0);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        scene.move(player, spots.get(0));
        Vec3 start = spots.get(spots.size() / 2).subtract(scene.spot(0, 0));
        Boss boss = beast(scene, start.x, start.z, 11);
        int[] bad = new int[4];
        List<String> notes = new ArrayList<>();
        each(
                scene,
                READY,
                READY + 2000,
                now -> {
                    if (now % 160 == 0) {
                        scene.move(player, spots.get(now * 7 / 160 % spots.size()));
                    }
                    if (boss.isGone()) {
                        return;
                    }
                    if (boss.getY() < scene.floor.getY() - 2) {
                        bad[0]++;
                    }
                    boolean stuck =
                            !scene.level.noBlockCollision(
                                    null, boss.getBoundingBox().deflate(0.1).move(0, 0.1, 0));
                    bad[1] = stuck ? bad[1] + 1 : 0;
                    bad[2] = Math.max(bad[2], bad[1]);
                    boolean lava = boss.isInLava();
                    bad[3] = lava ? bad[3] + 1 : 0;
                    if (stuck && notes.size() < 5) {
                        notes.add(boss.animation() + boss.position().subtract(scene.spot(0, 0)));
                    }
                });
        scene.after(
                READY + 2001,
                () -> {
                    SlopBosses.LOGGER.info(
                            "The beast in the ruin: lost "
                                    + lost(player)
                                    + ", in a wall for "
                                    + bad[2]
                                    + " "
                                    + notes
                                    + ", low "
                                    + bad[0]
                                    + ", at "
                                    + boss.position().subtract(scene.spot(0, 0)));
                    scene.near(bad[0], 0, 0, "Ticks under the floor");
                    scene.check(bad[2] <= 2, "In a wall: " + notes);
                    scene.check(lost(player) > 100, "She gets at them: " + lost(player));
                    scene.check(boss.isAlive(), "She lives");
                    scene.end();
                });
    }

    private static ItemStack armor(Scene scene, Item item) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(
                scene.level
                        .registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.PROTECTION),
                4);
        return stack;
    }

    private static void fight(
            GameTestHelper helper, int place, long seed, boolean careful, boolean enchanted) {
        Scene scene = new Scene(helper, place);
        ServerPlayer player = scene.player(0, 8);
        Item[] netherite = {
            Items.NETHERITE_HELMET,
            Items.NETHERITE_CHESTPLATE,
            Items.NETHERITE_LEGGINGS,
            Items.NETHERITE_BOOTS
        };
        EquipmentSlot[] slots = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };
        for (int i = 0; i < 4; i++) {
            player.setItemSlot(
                    slots[i], enchanted ? armor(scene, netherite[i]) : new ItemStack(netherite[i]));
        }
        // Nothing puts on the armor of a player whom no game steers.
        player.getAttribute(Attributes.ARMOR).setBaseValue(20);
        player.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(12);
        Boss boss = beast(scene, 0, -6, seed);
        Fencer fencer = new Fencer(scene, player, boss, careful);
        Set<String> moves = new HashSet<>();
        List<String> hurts = new ArrayList<>();
        float[] health = {player.getHealth()};
        int[] over = new int[1];
        int end = 20 * 200;
        each(
                scene,
                READY,
                READY + end,
                now -> {
                    if (over[0] > 0) {
                        if (now == over[0]) {
                            scene.end();
                        }
                        return;
                    }
                    moves.addAll(boss.attacks().running());
                    fencer.tick();
                    if (player.getHealth() < health[0] - 0.01) {
                        hurts.add(
                                (now - READY) / 20
                                        + "s "
                                        + player.getLastDamageSource().getMsgId().substring(20)
                                        + " "
                                        + Math.round((health[0] - player.getHealth()) * 10) / 10.0
                                        + " "
                                        + boss.animation()
                                        + " "
                                        + Math.round(boss.distanceTo(player) * 10) / 10.0);
                    }
                    health[0] = player.getHealth();
                    boolean won = !boss.isAlive();
                    if (!won && player.isAlive() && now < READY + end - 1) {
                        return;
                    }
                    over[0] = now + 1;
                    SlopBosses.LOGGER.info(
                            "The beast, seed %d, careful %s, enchanted %s: %s after %d s, %d blows, her health %.0f, moves %s, hurt %s"
                                    .formatted(
                                            seed,
                                            careful,
                                            enchanted,
                                            won ? "won" : player.isAlive() ? "no end" : "died",
                                            (now - READY) / 20,
                                            fencer.blows,
                                            boss.getHealth(),
                                            moves,
                                            hurts));
                    if (careful) {
                        scene.check(won, "They win");
                        scene.check(hurts.isEmpty(), "Without a scratch: " + hurts);
                        int seconds = (now - READY) / 20;
                        scene.check(
                                seconds >= 75 && seconds <= 130,
                                "In a minute and a half to two: " + seconds);
                        scene.check(
                                moves.containsAll(Set.of("swipes", "pool", "volley")),
                                "All she can do came: " + moves);
                    } else {
                        scene.check(!won, "Who only strikes loses");
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 4200)
    public void whoAnswersWhatTheySeeWinsUnhurt(GameTestHelper helper) {
        fight(helper, 1400, 1, true, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 4200)
    public void andWithOtherLuckToo(GameTestHelper helper) {
        fight(helper, 1401, 2, true, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 4200)
    public void andWithAnother(GameTestHelper helper) {
        fight(helper, 1402, 3, true, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 4200)
    public void whoOnlyStrikesDies(GameTestHelper helper) {
        fight(helper, 1403, 1, false, false);
    }
}
