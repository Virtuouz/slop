package io.github.virtuouz.slop.events;

import static io.github.virtuouz.slop.events.EventsGameTest.bags;
import static io.github.virtuouz.slop.events.EventsGameTest.join;
import static io.github.virtuouz.slop.events.EventsGameTest.leave;
import static io.github.virtuouz.slop.events.EventsGameTest.mobs;
import static io.github.virtuouz.slop.events.EventsGameTest.reset;
import static io.github.virtuouz.slop.events.EventsGameTest.restart;

import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SwarmGameTest implements FabricGameTest {
    private static final ResourceLocation ID = ResourceLocation.parse("test:swarm");

    enum Kind {
        WOOD,
        OPEN,
        STONE,
        UNDERGROUND,
        AIR,
        WATER,
        STORAGE,
        LAVA,
        EDGE,
        GRIEF_OFF,
        GLASS
    }

    static final class House implements AutoCloseable {
        final ServerLevel level;
        final GameTestHelper h;
        final BlockPos pos;
        final BlockPos door;
        final ServerPlayer player;
        final Kind kind;
        final List<BlockPos> stores = new ArrayList<>();
        final List<ItemFrame> frames = new ArrayList<>();
        final List<BlockPos> built = new ArrayList<>();
        final boolean grief;
        final Set<ChunkPos> held = new HashSet<>();
        EventBook book;

        House(GameTestHelper h, Kind kind) {
            this(h, kind, 0);
        }

        /**
         * @param away blocks to the east, for chunks that no other test holds
         */
        House(GameTestHelper h, Kind kind, int away) {
            this.h = h;
            this.kind = kind;
            level = h.getLevel();
            grief = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            level.getGameRules()
                    .getRule(GameRules.RULE_MOBGRIEFING)
                    .set(kind != Kind.GRIEF_OFF, null);
            var center = h.absolutePos(new BlockPos(2 + away, 38, 2));
            int x = center.getX() >> 4;
            int z = center.getZ() >> 4;
            if (kind == Kind.EDGE) {
                while (level.getChunkSource().getChunkNow(x + 1, z) != null) x++;
            }
            pos = new BlockPos(x * 16 + (kind == Kind.EDGE ? 14 : 8), center.getY(), z * 16 + 8);
            door = pos.south(4);
            if (kind != Kind.EDGE) hold(true);
            var timber =
                    switch (kind) {
                        case WOOD, OPEN, GRIEF_OFF -> true;
                        default -> false;
                    };
            int r = kind == Kind.AIR || kind == Kind.EDGE ? 5 : 20;
            for (var p : BlockPos.betweenClosed(pos.offset(-r, -1, -r), pos.offset(r, -1, r))) {
                boolean inside =
                        Math.abs(p.getX() - pos.getX()) <= 4
                                && Math.abs(p.getZ() - pos.getZ()) <= 4;
                if (kind == Kind.EDGE && p.getX() > pos.getX()) continue;
                put(p, kind == Kind.WATER && !inside ? Blocks.WATER : Blocks.STONE);
                if (kind == Kind.UNDERGROUND) put(p.above(14), Blocks.STONE);
                if (!inside) continue;
                for (int y = 1; y <= 4; y++) {
                    if (y < 4
                            && Math.abs(p.getX() - pos.getX()) < 4
                            && Math.abs(p.getZ() - pos.getZ()) < 4) continue;
                    put(p.above(y), timber ? Blocks.OAK_PLANKS : Blocks.STONE);
                    PlacedBlocks.set(level, p.above(y), true);
                }
            }
            if (timber) {
                put(pos.east(4), Blocks.GLASS);
                put(pos.east(4).above(), Blocks.GLASS);
                for (int i = 1; i <= 5; i++) put(door.south(i).below(), Blocks.DIRT_PATH);
                var lower =
                        Blocks.OAK_DOOR
                                .defaultBlockState()
                                .setValue(DoorBlock.OPEN, kind == Kind.OPEN);
                level.setBlock(door, lower, 18);
                level.setBlock(
                        door.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
            }
            if (kind == Kind.LAVA || kind == Kind.GLASS) {
                put(door, Blocks.GLASS);
                put(door.above(), Blocks.GLASS);
                if (kind == Kind.LAVA) put(door.north(), Blocks.LAVA);
            }
            for (int i = 0; i < (kind == Kind.STORAGE ? 4 : 1); i++) {
                var row = pos.north(3).south(i * 2).west(3);
                int n = 0;
                for (var block : List.of(Blocks.CHEST, Blocks.BARREL, Blocks.FURNACE)) {
                    var p = row.east(n++);
                    put(p, Blocks.WHITE_WOOL);
                    put(p.above(), block);
                    stores.add(p.above());
                    ((Container) level.getBlockEntity(p.above()))
                            .setItem(0, new ItemStack(Items.DIAMOND, 3));
                }
                var support = row.above(2);
                put(support, Blocks.WHITE_WOOL);
                var frame = new ItemFrame(level, support.east(), Direction.EAST);
                frame.setItem(new ItemStack(Items.EMERALD), false);
                level.addFreshEntity(frame);
                frames.add(frame);
            }
            player = join(h, pos);
            player.setRespawnPosition(level.dimension(), pos.north(), 0, true, false);
            book = reset(level);
            level.random.setSeed(224L);
        }

        /**
         * Attackers only appear where entities tick. The game holds just the chunks under the
         * tests, so without this it depends on the neighbors and on the computer whether any can.
         */
        void hold(boolean on) {
            var around =
                    ChunkPos.rangeClosed(
                                    new ChunkPos(pos.offset(-24, 0, -24)),
                                    new ChunkPos(pos.offset(24, 0, 24)))
                            .toList();
            for (var chunk : around) {
                if (on && level.setChunkForced(chunk.x, chunk.z, true)) held.add(chunk);
                if (!on && held.remove(chunk)) level.setChunkForced(chunk.x, chunk.z, false);
            }
            if (!on) {
                while (level.getChunkSource().pollTask()) {}
                return;
            }
            long giveUp = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
            while (!around.stream().allMatch(this::ticks)) {
                h.assertTrue(System.nanoTime() < giveUp, "The chunks around the house don't tick");
                if (!level.getChunkSource().pollTask()) LockSupport.parkNanos(100_000);
            }
        }

        private boolean ticks(ChunkPos chunk) {
            return level.isPositionEntityTicking(chunk.getWorldPosition());
        }

        void put(BlockPos p, Block block) {
            level.setBlock(p, block.defaultBlockState(), 18);
            built.add(p.immutable());
        }

        void check() {
            for (var p : stores) {
                h.assertTrue(
                        level.getBlockEntity(p) instanceof Container c
                                && c.getItem(0).is(Items.DIAMOND)
                                && c.getItem(0).getCount() == 3,
                        "Storage changed " + p);
                h.assertTrue(
                        level.getBlockState(p.below()).is(Blocks.WHITE_WOOL),
                        "Storage support removed");
            }
            for (var frame : frames)
                h.assertTrue(
                        frame.isAlive() && frame.survives() && frame.getItem().is(Items.EMERALD),
                        "Frame lost");
        }

        @Override
        public void close() {
            reset(level);
            leave(player);
            level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(grief, null);
            frames.forEach(ItemFrame::discard);
            for (var p : built.reversed()) {
                if (level.getBlockEntity(p) instanceof Container c) c.clearContent();
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
            }
            for (var drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(8)))
                drop.discard();
            hold(false);
        }
    }

    private static void defend(GameTestHelper h, Kind kind) {
        try (var house = new House(h, kind)) {
            var book = house.book;
            var level = house.level;
            var pos = house.pos;
            var door = house.door;
            boolean cancel =
                    switch (kind) {
                        case AIR, WATER, UNDERGROUND, EDGE -> true;
                        default -> false;
                    };
            boolean enter = kind == Kind.WOOD || kind == Kind.OPEN || kind == Kind.GLASS;
            var forced = new HashSet<>(level.getForcedChunks());
            if (kind == Kind.EDGE) unloaded(house);
            h.assertTrue(book.start(ID, house.player), "Rejected " + kind);
            var run = book.running.get(ID);
            double closest = Double.MAX_VALUE;
            int moved = 0;
            int firstBreak = -1;
            var original = level.getBlockState(door);
            boolean inside = false;
            for (int tick = 0; tick < 660 && !book.running.isEmpty(); tick++) {
                book.tick();
                var mobs = mobs(level, run.run);
                if (tick < 22 || cancel)
                    h.assertTrue(mobs.isEmpty(), "Spawned without survey or approach");
                if (level.getBlockState(door) != original && firstBreak < 0) firstBreak = tick;
                for (var mob : mobs) {
                    if (mob.tickCount == 0) {
                        h.assertTrue(
                                !mob.save(new CompoundTag())
                                        && !mob.saveAsPassenger(new CompoundTag()),
                                "Saved in chunk");
                        h.assertTrue(mob.distanceToSqr(pos.getCenter()) > 64, "Spawned inside");
                        mob.getRandom().setSeed(224L);
                    } else h.assertTrue(mob.getTarget() == house.player, "Wrong target");
                    var before = mob.position();
                    level.tickNonPassenger(mob);
                    closest = Math.min(closest, mob.distanceToSqr(pos.getCenter()));
                    if (tick > 400 && mob.distanceToSqr(before) > 0.0025) moved++;
                    if (mob.distanceToSqr(pos.getCenter()) < 9) inside = true;
                }
                if (tick % 20 == 0) house.check();
            }
            house.check();
            h.assertTrue(forced.equals(level.getForcedChunks()), "Forced chunks");
            h.assertTrue(book.running.isEmpty() && mobs(level, run.run).isEmpty(), "Survivors");
            if (cancel) {
                h.assertTrue(
                        bags(house.player) == 0
                                && book.lastFailures.getOrDefault(ID, "").contains("surface"),
                        "Missing cancellation or paid " + kind);
                if (kind == Kind.EDGE) unloaded(house);
                h.succeed();
                return;
            }
            h.assertTrue(
                    closest < 64 && inside == enter,
                    "Approach " + kind + " closest squared " + closest + " entered " + inside);
            h.assertTrue(bags(house.player) == 0, "Paid for hiding");
            if (kind == Kind.WOOD || kind == Kind.OPEN || kind == Kind.GRIEF_OFF) {
                h.assertTrue(
                        level.getBlockState(pos.east(4)).is(Blocks.GLASS)
                                && level.getBlockState(pos.east(4).above()).is(Blocks.GLASS),
                        "Did not prefer door");
            }
            if (kind == Kind.WOOD || kind == Kind.GLASS) {
                h.assertTrue(
                        firstBreak >= 102
                                && level.getBlockState(door).isAir()
                                && level.getBlockState(door.above()).isAir(),
                        "Failed or rushed breach " + firstBreak);
                var item = kind == Kind.WOOD ? Items.OAK_DOOR : Items.GLASS;
                int drops =
                        level
                                .getEntitiesOfClass(ItemEntity.class, new AABB(door).inflate(3))
                                .stream()
                                .filter(d -> d.getItem().is(item))
                                .mapToInt(d -> d.getItem().getCount())
                                .sum();
                h.assertTrue(drops == (kind == Kind.WOOD ? 1 : 2), "Wrong drops " + drops);
            } else {
                h.assertTrue(firstBreak == -1, "Touched " + kind);
                if (!enter) h.assertTrue(moved > 100, "Stalled at wall");
                if (kind == Kind.LAVA)
                    h.assertTrue(
                            level.getBlockState(door.above()).is(Blocks.GLASS), "Leaky window");
            }
        }
        h.succeed();
    }

    private static void unloaded(House house) {
        var p = house.pos.east(3);
        house.h.assertTrue(
                house.level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null,
                "Loaded other half");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeWood(GameTestHelper h) {
        defend(h, Kind.WOOD);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeOpen(GameTestHelper h) {
        defend(h, Kind.OPEN);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeStone(GameTestHelper h) {
        defend(h, Kind.STONE);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeUnderground(GameTestHelper h) {
        defend(h, Kind.UNDERGROUND);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeAir(GameTestHelper h) {
        defend(h, Kind.AIR);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeWater(GameTestHelper h) {
        defend(h, Kind.WATER);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeStorage(GameTestHelper h) {
        defend(h, Kind.STORAGE);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeLava(GameTestHelper h) {
        defend(h, Kind.LAVA);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeEdge(GameTestHelper h) {
        defend(h, Kind.EDGE);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeGriefOff(GameTestHelper h) {
        defend(h, Kind.GRIEF_OFF);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void siegeGlass(GameTestHelper h) {
        defend(h, Kind.GLASS);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ignoreHostileTagAndRecheckBeforeRemoving(GameTestHelper h) {
        try (var f = new House(h, Kind.STORAGE)) {
            var level = f.level;
            var breach = new Breach(level, 2, 60);
            for (var p : f.stores) {
                h.assertTrue(level.getBlockState(p).is(Breach.WEAK), "Missing hostile tag");
                h.assertTrue(!breach.allowed(p) && !breach.allowed(p.below()), "Exposed storage");
            }
            for (var frame : f.frames)
                h.assertTrue(!breach.allowed(frame.getPos().west()), "Exposed hanging frame");
            var p = f.door;
            for (var block : List.of(Blocks.STONE, Blocks.COMPOSTER, Blocks.LECTERN)) {
                f.put(p, block);
                h.assertTrue(!breach.allowed(p), "Unsafe " + block);
            }
            var mob = EntityType.VINDICATOR.create(level);
            mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 1.5);
            f.put(p, Blocks.GLASS);
            var hanging = new ItemFrame(level, p.south(), Direction.SOUTH);
            hanging.setItem(new ItemStack(Items.DIAMOND), false);
            level.addFreshEntity(hanging);
            f.frames.add(hanging);
            h.assertTrue(!breach.allowed(p), "Frame alone should protect glass");
            hanging.discard();
            f.frames.remove(hanging);
            f.put(p.above(), Blocks.POTTED_POPPY);
            h.assertTrue(!breach.allowed(p), "Unprotected pot support");
            f.put(p.above(), Blocks.STONE);
            for (var fluid : List.of(Blocks.WATER, Blocks.LAVA)) {
                h.assertTrue(breach.work(mob, p) && !breach.work(mob, p), "Worker limit");
                for (int i = 0; i < 59; i++) h.assertTrue(breach.tick(mob), "Lost breach");
                f.put(p.north(), fluid);
                h.assertTrue(!breach.tick(mob) && level.getBlockState(p).is(Blocks.GLASS), "Spill");
                f.put(p.north(), Blocks.AIR);
            }
            h.assertTrue(breach.work(mob, p), "No glass target");
            f.put(p, Blocks.BARREL);
            h.assertTrue(
                    !breach.tick(mob)
                            && breach.left == 2
                            && level.getBlockState(p).is(Blocks.BARREL),
                    "Hit replacement");
            f.check();
        }
        h.succeed();
    }

    // The home is surveyed anew, then each of the 12 may try 64 places, 4 in a tick. One at a time.
    private static final int RETURN = 25 + 12 * 16;

    /** One tick later: how many attackers are there. Nobody is lost on the way. */
    private static int next(GameTestHelper h, EventBook book, House f, String after) {
        book.tick();
        var run = book.running.get(ID);
        h.assertTrue(run != null, "The siege ended" + after);
        int saved = run.waves.save().size();
        h.assertTrue(saved == 12, "Saved " + saved + " attackers instead of 12" + after);
        return mobs(f.level, run.run).size();
    }

    /**
     * What the saved attackers say the wave may still break. They share it, so it is one number.
     */
    private static Set<Integer> budgets(EventRun run) {
        var saved = run.waves.save();
        var all = new TreeSet<Integer>();
        for (int i = 0; i < saved.size(); i++) all.add(saved.getCompound(i).getInt("blocks"));
        return all;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void restartWithSwarm(GameTestHelper h) throws IOException {
        try (var f = new House(h, Kind.WOOD)) {
            var book = f.book;
            h.assertTrue(
                    book.definitions.containsKey(SlopEvents.id("swarm"))
                            && !book.start(SlopEvents.id("swarm"), f.player),
                    "Shipped swarm is missing or enabled");
            var other = join(h, f.pos.east());
            try {
                book.start(ID, f.player);
                var run = book.running.get(ID);
                run.pressure = 50;
                book.tick();
                h.assertTrue(run.waves.save().size() == 12, "Player or pressure scaling");
                var full = budgets(run);
                for (int i = 0; i < 500 && !f.level.getBlockState(f.door).isAir(); i++) {
                    book.tick();
                    mobs(f.level, run.run).forEach(f.level::tickNonPassenger);
                }
                h.assertTrue(f.level.getBlockState(f.door).isAir(), "No breach before crash");
                var spent = budgets(run);
                h.assertTrue(
                        full.equals(Set.of(2)) && spent.equals(Set.of(1)),
                        "The door took the wave's blocks from " + full + " to " + spent);
                for (boolean crash : List.of(true, false)) {
                    String after = crash ? " after the crash" : " after the restart";
                    book = restart(h, book, crash);
                    h.assertTrue(mobs(f.level, run.run).isEmpty(), "Stray attacker" + after);
                    int back = 0;
                    int ticks = 0;
                    for (; ticks < RETURN && back < 12; ticks++) back = next(h, book, f, after);
                    h.assertTrue(
                            back == 12, back + " of 12 back" + after + " in " + ticks + " ticks");
                    // A wave that came twice would go on arriving.
                    for (int i = 0; i < 20; i++) {
                        back = next(h, book, f, after);
                        h.assertTrue(back == 12, back + " attackers instead of 12" + after);
                    }
                    var now = budgets(book.running.get(ID));
                    h.assertTrue(now.equals(spent), "Blocks " + now + " not " + spent + after);
                }
                book.stop(book.running.get(ID), false);
                h.assertTrue(
                        mobs(f.level, run.run).isEmpty() && bags(f.player) == 0, "Stop leaked");
                f.check();
            } finally {
                leave(other);
            }
        }
        h.succeed();
    }

    /** A server that has just started may take seconds for the chunks around its first player. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void restartBeforeTheChunksAreThere(GameTestHelper h) throws IOException {
        try (var f = new House(h, Kind.WOOD, 512)) {
            var book = f.book;
            h.assertTrue(book.start(ID, f.player), "Start");
            var id = book.running.get(ID).run;
            for (int i = 0; i < RETURN && mobs(f.level, id).size() < 6; i++) book.tick();
            h.assertTrue(mobs(f.level, id).size() == 6, "Not all there before the restart");
            book = restart(h, book, true);
            f.hold(false);
            h.assertTrue(!f.ticks(new ChunkPos(f.pos)), "Still ticks");
            for (int i = 0; i < 100; i++) {
                book.tick();
                h.assertTrue(book.running.containsKey(ID), "Given up after " + i + " ticks");
            }
            f.hold(true);
            for (int i = 0; i < RETURN && mobs(f.level, id).size() < 6; i++) book.tick();
            int back = mobs(f.level, id).size();
            h.assertTrue(back == 6, back + " of 6 back once the chunks were there");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void surveyAndFallback(GameTestHelper h) {
        try (var f = new House(h, Kind.WOOD)) {
            var cache = f.book.homes;
            var scan = cache.near(f.player, 32);
            for (int tick = 0; tick < 22; tick++)
                h.assertTrue(
                        !scan.ready(f.level, tick) && !scan.ready(f.level, tick),
                        "Survey too fast");
            h.assertTrue(
                    scan.ready(f.level, 22)
                            && scan.result(f.pos).width() == 5
                            && scan == cache.near(f.player, 32),
                    "Missed placed house or cache");
            f.player.setRespawnPosition(f.level.dimension(), f.pos.east(200), 0, true, false);
            h.assertTrue(cache.near(f.player, 32) == null, "Searched distant home");
            var empty = new Home.Survey(f.pos.above(12), 100);
            for (int i = 0; i < 23; i++) empty.ready(f.level, i);
            h.assertTrue(empty.result(f.pos).center().equals(f.pos), "Empty respawn was a home");
            f.book.start(ID, f.player);
            var run = f.book.running.get(ID);
            for (int i = 0; i < 10; i++) f.book.tick();
            h.assertTrue(!mobs(f.level, run.run).isEmpty(), "No fallback");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyPlayers(GameTestHelper h) {
        try (var f = new House(h, Kind.STONE)) {
            var level = f.level;
            var wolf = EntityType.WOLF.create(level);
            wolf.tame(f.player);
            var others =
                    List.<LivingEntity>of(
                            wolf, EntityType.VILLAGER.create(level), EntityType.COW.create(level));
            try {
                f.book.start(ID, f.player);
                var run = f.book.running.get(ID);
                for (int i = 0; i < 45; i++) f.book.tick();
                var attackers = mobs(level, run.run);
                var attacker = attackers.getFirst();
                for (var other : others) {
                    other.moveTo(attacker.position().add(0.5, 0, 0));
                    level.addFreshEntity(other);
                }
                for (int i = 0; i < 80; i++) {
                    attacker.setLastHurtByMob(others.get(i % others.size()));
                    f.book.tick();
                    for (var mob : attackers) {
                        level.tickNonPassenger(mob);
                        h.assertTrue(mob.getTarget() == f.player, "Switched away from player");
                    }
                }
                for (var other : others)
                    h.assertTrue(other.getHealth() == other.getMaxHealth(), "Bystander hurt");
            } finally {
                others.forEach(LivingEntity::discard);
            }
            for (var type :
                    List.of(
                            EntityType.CREEPER,
                            EntityType.WITHER,
                            EntityType.RAVAGER,
                            EntityType.GHAST)) {
                boolean blocked = false;
                try {
                    Swarm.type(EntityType.getKey(type));
                } catch (IllegalArgumentException expected) {
                    blocked = true;
                }
                h.assertTrue(blocked, "Admitted " + type);
            }
        }
        h.succeed();
    }

    private static EventRun begin(House f, boolean swarm, String success, int ticks) {
        String type = swarm ? "swarm" : "wave";
        String mob = swarm ? "vindicator" : "spider";
        String end = success.isEmpty() ? "" : "\"success\":\"" + success + "\"";
        var json =
                GsonHelper.parse(
                        """
                        {"radius":32,"end":{%s},"phases":[{"name":"defense","ticks":%d,"until":"clear",
                          "actions":[{"id":"slop_events:%s","mob":"minecraft:%s","count":1}]}],
                          "reward":"slop_events:example"}
                        """
                                .formatted(end, ticks, type, mob));
        f.book.add(EventDefinition.read(f.level.getServer(), ID, json));
        f.h.assertTrue(f.book.start(ID, f.player), "Start " + type);
        var run = f.book.running.get(ID);
        run.fought(f.player.getUUID());
        return run;
    }

    private static Mob spawn(House f, EventRun run) {
        for (int i = 0; i < 80; i++) {
            f.book.tick();
            var live = mobs(f.level, run.run);
            if (!live.isEmpty()) return live.getFirst();
        }
        throw new AssertionError("No attacker");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void successRules(GameTestHelper h) {
        for (boolean swarm : List.of(true, false)) {
            for (String success : List.of("", "survive", "clear")) {
                try (var f = new House(h, Kind.STONE)) {
                    var run = begin(f, swarm, success, 140);
                    var mob = spawn(f, run);
                    for (int i = 0; i < 141; i++) f.book.tick();
                    boolean pay = success.equals("survive") || success.isEmpty() && !swarm;
                    h.assertTrue(
                            mob.isRemoved()
                                    && f.book.running.isEmpty()
                                    && bags(f.player) == (pay ? 1 : 0),
                            "Timeout swarm=" + swarm + " success=" + success);
                }
            }
        }
        try (var f = new House(h, Kind.STONE)) {
            var run = begin(f, true, "", 140);
            spawn(f, run).kill();
            f.book.tick();
            h.assertTrue(
                    f.book.running.isEmpty() && bags(f.player) == 1, "No reward after last death");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void newSideAfterMinute(GameTestHelper h) {
        try (var f = new House(h, Kind.STONE)) {
            var run = begin(f, true, "", 1650);
            var mob = spawn(f, run);
            var pit = f.pos.east(10).below(4);
            for (var p : BlockPos.betweenClosed(pit.offset(-1, -1, -1), pit.offset(1, 3, 1)))
                f.put(
                        p,
                        p.getX() == pit.getX() && p.getZ() == pit.getZ() && p.getY() >= pit.getY()
                                ? Blocks.AIR
                                : Blocks.STONE);
            mob.moveTo(pit, 0, 0);
            mob.setHealth(7);
            for (int i = 0; i < 1199; i++) {
                f.book.tick();
                f.level.tickNonPassenger(mob);
                h.assertTrue(mob.blockPosition().equals(pit), "Recalled early");
            }
            for (int i = 0; i < 220 && mob.blockPosition().equals(pit); i++) f.book.tick();
            h.assertTrue(
                    mob.isAlive()
                            && mob.getHealth() == 7
                            && mob.getX() < f.pos.getX() + 0.5
                            && SpawnSites.covered(f.level, mob.getBoundingBox()),
                    "Failed to move hidden attacker to other side");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void neighboringHomes(GameTestHelper h) {
        try (var f = new House(h, Kind.OPEN)) {
            var center = f.pos.east(13);
            var other = join(h, center);
            try {
                other.setRespawnPosition(f.level.dimension(), center, 0, true, false);
                for (var p :
                        BlockPos.betweenClosed(center.offset(-3, 0, -3), center.offset(3, 3, 3))) {
                    if (p.getY() == center.getY() + 3
                            || Math.abs(p.getX() - center.getX()) == 3
                            || Math.abs(p.getZ() - center.getZ()) == 3) {
                        f.put(p, Blocks.STONE);
                        PlacedBlocks.set(f.level, p, true);
                    }
                }
                f.put(center.south(3), Blocks.AIR);
                f.put(center.south(3).above(), Blocks.AIR);
                var run = begin(f, true, "", 900);
                var first = spawn(f, run);
                for (int i = 0; i < 40; i++) f.book.tick();
                var second =
                        mobs(f.level, run.run).stream()
                                .filter(m -> m != first)
                                .findFirst()
                                .orElseThrow();
                first.moveTo(f.pos.south(9), 0, 0);
                second.moveTo(center.south(9), 0, 0);
                for (int i = 0; i < 130; i++) {
                    f.book.tick();
                    f.level.tickNonPassenger(first);
                    f.level.tickNonPassenger(second);
                }
                h.assertTrue(
                        first.isWithinMeleeAttackRange(f.player)
                                && second.isWithinMeleeAttackRange(other),
                        "Ignored second home");
                other.moveTo(center.south(10), 0, 0);
                f.put(f.door, Blocks.STONE);
                f.put(f.door.above(), Blocks.STONE);
                for (int i = 0; i < 160; i++) f.book.tick();
                first.moveTo(f.pos.south(5), 0, 0);
                for (int i = 0; i < 180; i++) {
                    f.book.tick();
                    f.level.tickNonPassenger(first);
                }
                h.assertTrue(
                        first.getTarget() == other && first.isWithinMeleeAttackRange(other),
                        "Preferred closer unreachable player");
            } finally {
                leave(other);
            }
        }
        h.succeed();
    }

    private static void climb(GameTestHelper h, boolean up) {
        try (var f = new House(h, Kind.STONE)) {
            var run = begin(f, true, "", 900);
            var mob = spawn(f, run);
            var low = f.pos.south(10).west(6).above(5);
            var high = low.east(12).above(8);
            for (int x = -2; x <= 14; x++) {
                int dy = Math.clamp(x - 2, 0, 8);
                var tile = low.east(x).above(dy - 1);
                if (x > 2 && x <= 10) {
                    f.put(tile, Blocks.OAK_STAIRS);
                    f.level.setBlock(
                            tile,
                            Blocks.OAK_STAIRS
                                    .defaultBlockState()
                                    .setValue(StairBlock.FACING, Direction.EAST),
                            18);
                } else f.put(tile, x == 1 ? Blocks.OAK_SLAB : Blocks.OAK_PLANKS);
            }
            f.player.moveTo(up ? high : low, 0, 0);
            for (int i = 0; i < 105; i++) f.book.tick();
            mob.moveTo(up ? low : high, 0, 0);
            for (int i = 0; i < 220; i++) {
                f.book.tick();
                f.level.tickNonPassenger(mob);
                if (mob.isWithinMeleeAttackRange(f.player)) break;
            }
            h.assertTrue(
                    mob.isWithinMeleeAttackRange(f.player),
                    "Stairs up=" + up + " stopped at " + mob.blockPosition().subtract(low));
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void upperFloor(GameTestHelper h) {
        climb(h, true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void cellar(GameTestHelper h) {
        climb(h, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swimToBank(GameTestHelper h) {
        try (var f = new House(h, Kind.OPEN)) {
            var run = begin(f, true, "", 900);
            var mob = spawn(f, run);
            var pool = f.pos.south(12);
            for (var p : BlockPos.betweenClosed(pool.offset(-5, -4, -4), pool.offset(5, -1, 4))) {
                int depth = p.getZ() < pool.getZ() - 2 ? 1 : 3;
                f.put(p, p.getY() < pool.getY() - depth ? Blocks.STONE : Blocks.WATER);
            }
            for (int i = 0; i < 140; i++) f.book.tick();
            mob.moveTo(pool.below(3), 0, 0);
            for (int i = 0; i < 300; i++) {
                f.book.tick();
                f.level.tickNonPassenger(mob);
                if (mob.isWithinMeleeAttackRange(f.player)) break;
            }
            h.assertTrue(
                    mob.isWithinMeleeAttackRange(f.player),
                    "Stranded at " + mob.position().subtract(pool.getCenter()));
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void dropLimit(GameTestHelper h) {
        try (var f = new House(h, Kind.STONE)) {
            var base = f.pos.above(8);
            f.put(base.below(), Blocks.STONE);
            f.put(base.east().above(2), Blocks.STONE);
            f.put(base.west().above(3), Blocks.STONE);
            var search = new Approach(f.level, new Breach(f.level, 0, 80), f.book.paths, true);
            for (int i = 0; i < 4; i++) {
                f.book.paths.tick();
                search.seek(Map.of(f.player.getUUID(), base));
            }
            h.assertTrue(
                    search.next(base.east().above(3)) != null
                            && search.next(base.west().above(4)) == null,
                    "Unsafe or absent drop");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ladder(GameTestHelper h) {
        try (var f = new House(h, Kind.STONE)) {
            var run = begin(f, true, "", 900);
            var mob = spawn(f, run);
            var low = f.pos.south(10);
            for (int i = 0; i < 6; i++) {
                f.put(low.above(i).north(), Blocks.STONE);
                f.put(low.above(i), Blocks.LADDER);
                f.level.setBlock(
                        low.above(i),
                        Blocks.LADDER
                                .defaultBlockState()
                                .setValue(LadderBlock.FACING, Direction.SOUTH),
                        18);
            }
            f.put(low.above(5).north(2), Blocks.STONE);
            f.player.moveTo(low.above(6).north(2), 0, 0);
            for (int i = 0; i < 110; i++) f.book.tick();
            for (var start : List.of(low.south(2), low.east(3), low.west(3))) {
                mob.moveTo(start, 0, 0);
                mob.setDeltaMovement(Vec3.ZERO);
                for (int i = 0; i < 180; i++) {
                    f.book.tick();
                    f.level.tickNonPassenger(mob);
                    if (mob.isWithinMeleeAttackRange(f.player)) break;
                }
                h.assertTrue(
                        mob.isWithinMeleeAttackRange(f.player),
                        "Ladder from "
                                + start.subtract(low)
                                + " stopped at "
                                + mob.position().subtract(low.getCenter()));
            }
        }
        h.succeed();
    }
}
